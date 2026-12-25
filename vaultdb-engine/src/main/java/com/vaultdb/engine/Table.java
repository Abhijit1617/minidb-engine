package com.vaultdb.engine;

import com.vaultdb.config.VaultConfig;
import com.vaultdb.index.BPlusTree;
import com.vaultdb.index.SecondaryIndex;
import com.vaultdb.model.Document;
import com.vaultdb.model.RecordId;
import com.vaultdb.model.Schema;
import com.vaultdb.query.Query;
import com.vaultdb.query.QueryExecutor;
import com.vaultdb.storage.BufferPoolManager;
import com.vaultdb.storage.DiskManager;
import com.vaultdb.storage.Page;
import com.vaultdb.storage.WriteAheadLog;

import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe persistent table backed by slotted disk pages, an LRU buffer pool,
 * a B+Tree primary index, and secondary indexes.
 */
public final class Table implements Closeable {
    private final Schema schema;
    private final BufferPoolManager bufferPool;
    private final WriteAheadLog wal;
    private final BPlusTree<Long, RecordId> primaryIndex;
    private final Map<String, SecondaryIndex> secondaryIndexes;
    private final AtomicLong idGenerator;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    Table(Schema schema, VaultConfig config, WriteAheadLog wal) {
        this.schema = schema;
        this.wal = wal;
        Path tableFile = config.getDataDirectory().resolve(schema.getTableName() + ".vdb");
        DiskManager diskManager = new DiskManager(tableFile, config.getPageSize());
        this.bufferPool = new BufferPoolManager(diskManager, config.getBufferPoolSize());
        this.primaryIndex = new BPlusTree<>(config.getBTreeOrder());
        this.secondaryIndexes = new LinkedHashMap<>();
        for (String idxField : schema.getIndexedFields()) {
            this.secondaryIndexes.put(idxField, new SecondaryIndex(idxField, config.getBTreeOrder()));
        }
        this.idGenerator = new AtomicLong(0);
        rebuildIndexesFromDisk();
    }

    public Schema getSchema() {
        return schema;
    }

    public Document insert(Document input) {
        lock.writeLock().lock();
        try {
            Document doc = input.copy();
            schema.validateAndNormalize(doc);
            long id = (doc.getId() > 0) ? doc.getId() : idGenerator.incrementAndGet();
            if (id > idGenerator.get()) {
                idGenerator.set(id);
            }
            doc.setId(id);

            if (primaryIndex.containsKey(id)) {
                throw new VaultException("Duplicate primary key id=" + id + " in table '" + schema.getTableName() + "'");
            }

            byte[] serialized = serialize(doc);
            if (wal != null) {
                wal.append(WriteAheadLog.OpType.INSERT, schema.getTableName(), id, serialized);
            }
            storeRecordInternal(doc, serialized);
            return doc;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public Optional<Document> findById(long id) {
        lock.readLock().lock();
        try {
            return Optional.ofNullable(fetchByIdInternal(id));
        } finally {
            lock.readLock().unlock();
        }
    }

    public List<Document> find(Query query) {
        lock.readLock().lock();
        try {
            return QueryExecutor.execute(
                    query,
                    secondaryIndexes,
                    this::fetchByIdInternal,
                    this::scanAllInternal
            );
        } finally {
            lock.readLock().unlock();
        }
    }

    public List<Document> findAll() {
        return find(Query.all());
    }

    public boolean update(long id, Document updatedInput) {
        lock.writeLock().lock();
        try {
            Document existing = fetchByIdInternal(id);
            if (existing == null) {
                return false;
            }
            Document updated = updatedInput.copy();
            updated.setId(id);
            schema.validateAndNormalize(updated);

            byte[] serialized = serialize(updated);
            if (wal != null) {
                wal.append(WriteAheadLog.OpType.UPDATE, schema.getTableName(), id, serialized);
            }

            deleteRecordInternal(id, existing);
            storeRecordInternal(updated, serialized);
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean delete(long id) {
        lock.writeLock().lock();
        try {
            Document existing = fetchByIdInternal(id);
            if (existing == null) {
                return false;
            }
            if (wal != null) {
                wal.append(WriteAheadLog.OpType.DELETE, schema.getTableName(), id, null);
            }
            deleteRecordInternal(id, existing);
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public long count() {
        lock.readLock().lock();
        try {
            return primaryIndex.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    public long getCacheHits() {
        return bufferPool.getCacheHits();
    }

    public long getCacheMisses() {
        return bufferPool.getCacheMisses();
    }

    void replayWalEntry(WriteAheadLog.LogEntry entry) {
        lock.writeLock().lock();
        try {
            long id = entry.docId();
            if (id > idGenerator.get()) {
                idGenerator.set(id);
            }
            Document existing = fetchByIdInternal(id);
            switch (entry.opType()) {
                case INSERT -> {
                    if (existing == null) {
                        Document doc = deserialize(entry.payload());
                        storeRecordInternal(doc, entry.payload());
                    }
                }
                case UPDATE -> {
                    if (existing != null) {
                        deleteRecordInternal(id, existing);
                    }
                    Document doc = deserialize(entry.payload());
                    storeRecordInternal(doc, entry.payload());
                }
                case DELETE -> {
                    if (existing != null) {
                        deleteRecordInternal(id, existing);
                    }
                }
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    void flush() {
        lock.writeLock().lock();
        try {
            bufferPool.flushAll();
        } finally {
            lock.writeLock().unlock();
        }
    }

    private void storeRecordInternal(Document doc, byte[] serialized) {
        RecordId rid = writeBytesToPage(serialized);
        primaryIndex.put(doc.getId(), rid);
        for (Map.Entry<String, SecondaryIndex> entry : secondaryIndexes.entrySet()) {
            entry.getValue().add(doc.get(entry.getKey()), doc.getId());
        }
    }

    private void deleteRecordInternal(long id, Document existing) {
        RecordId rid = primaryIndex.remove(id);
        if (rid != null) {
            Page page = bufferPool.fetchPage(rid.getPageId());
            page.deleteRecord(rid.getSlotId());
        }
        for (Map.Entry<String, SecondaryIndex> entry : secondaryIndexes.entrySet()) {
            entry.getValue().remove(existing.get(entry.getKey()), id);
        }
    }

    private RecordId writeBytesToPage(byte[] serialized) {
        int pageCount = bufferPool.getPageCount();
        if (pageCount > 0) {
            Page lastPage = bufferPool.fetchPage(pageCount - 1);
            int slot = lastPage.insertRecord(serialized);
            if (slot >= 0) {
                return new RecordId(lastPage.getPageId(), slot);
            }
        }
        Page newPage = bufferPool.newPage();
        int slot = newPage.insertRecord(serialized);
        if (slot < 0) {
            throw new StorageException("Record size (" + serialized.length + " bytes) exceeds page capacity");
        }
        return new RecordId(newPage.getPageId(), slot);
    }

    private Document fetchByIdInternal(long id) {
        RecordId rid = primaryIndex.get(id);
        if (rid == null) {
            return null;
        }
        Page page = bufferPool.fetchPage(rid.getPageId());
        byte[] bytes = page.readRecord(rid.getSlotId());
        if (bytes == null) {
            return null;
        }
        return deserialize(bytes);
    }

    private List<Document> scanAllInternal() {
        List<RecordId> rids = primaryIndex.scanAll();
        List<Document> docs = new ArrayList<>(rids.size());
        for (RecordId rid : rids) {
            Page page = bufferPool.fetchPage(rid.getPageId());
            byte[] bytes = page.readRecord(rid.getSlotId());
            if (bytes != null) {
                docs.add(deserialize(bytes));
            }
        }
        return docs;
    }

    private void rebuildIndexesFromDisk() {
        int pageCount = bufferPool.getPageCount();
        long maxId = 0;
        for (int pageId = 0; pageId < pageCount; pageId++) {
            Page page = bufferPool.fetchPage(pageId);
            int slots = page.getSlotCount();
            for (int slotId = 0; slotId < slots; slotId++) {
                byte[] raw = page.readRecord(slotId);
                if (raw == null) {
                    continue;
                }
                Document doc = deserialize(raw);
                primaryIndex.put(doc.getId(), new RecordId(pageId, slotId));
                for (Map.Entry<String, SecondaryIndex> entry : secondaryIndexes.entrySet()) {
                    entry.getValue().add(doc.get(entry.getKey()), doc.getId());
                }
                if (doc.getId() > maxId) {
                    maxId = doc.getId();
                }
            }
        }
        idGenerator.set(maxId);
    }

    private static byte[] serialize(Document doc) {
        try {
            return doc.toBytes();
        } catch (IOException e) {
            throw new StorageException("Failed to serialize document id=" + doc.getId(), e);
        }
    }

    private static Document deserialize(byte[] bytes) {
        try {
            return Document.fromBytes(bytes);
        } catch (IOException e) {
            throw new StorageException("Failed to deserialize document", e);
        }
    }

    @Override
    public void close() throws IOException {
        lock.writeLock().lock();
        try {
            bufferPool.close();
        } finally {
            lock.writeLock().unlock();
        }
    }
}
