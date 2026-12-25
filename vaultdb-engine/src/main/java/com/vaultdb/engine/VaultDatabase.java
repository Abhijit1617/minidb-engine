package com.vaultdb.engine;

import com.vaultdb.config.VaultConfig;
import com.vaultdb.model.Schema;
import com.vaultdb.storage.WriteAheadLog;

import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Entry point for opening and managing a VaultDB instance.
 * Coordinates table registration, WAL crash recovery, checkpointing, and graceful shutdown.
 */
public final class VaultDatabase implements Closeable {
    private final VaultConfig config;
    private final WriteAheadLog wal;
    private final Map<String, Table> tables = new LinkedHashMap<>();
    private final List<WriteAheadLog.LogEntry> pendingRecoveryEntries;

    private VaultDatabase(VaultConfig config) {
        this.config = config;
        try {
            Files.createDirectories(config.getDataDirectory());
        } catch (IOException e) {
            throw new StorageException("Could not create data directory: " + config.getDataDirectory(), e);
        }

        if (config.isWalEnabled()) {
            this.wal = new WriteAheadLog(config.getDataDirectory().resolve("vault.wal"));
            this.pendingRecoveryEntries = this.wal.readAllEntries();
        } else {
            this.wal = null;
            this.pendingRecoveryEntries = Collections.emptyList();
        }
    }

    public static VaultDatabase open(VaultConfig config) {
        return new VaultDatabase(config);
    }

    public synchronized Table openTable(Schema schema) {
        Table existing = tables.get(schema.getTableName());
        if (existing != null) {
            return existing;
        }
        Table table = new Table(schema, config, wal);

        // Replay any uncheckpointed WAL entries belonging to this table
        for (WriteAheadLog.LogEntry entry : pendingRecoveryEntries) {
            if (entry.tableName().equals(schema.getTableName())) {
                table.replayWalEntry(entry);
            }
        }
        tables.put(schema.getTableName(), table);
        return table;
    }

    public synchronized Table getTable(String tableName) {
        Table table = tables.get(tableName);
        if (table == null) {
            throw new VaultException("Table not registered: " + tableName);
        }
        return table;
    }

    /**
     * Flushes all dirty pages to disk and truncates the WAL safely.
     */
    public synchronized void checkpoint() {
        for (Table table : tables.values()) {
            table.flush();
        }
        if (wal != null) {
            wal.truncate();
        }
    }

    @Override
    public synchronized void close() throws IOException {
        checkpoint();
        for (Table table : tables.values()) {
            table.close();
        }
        tables.clear();
        if (wal != null) {
            wal.close();
        }
    }
}
