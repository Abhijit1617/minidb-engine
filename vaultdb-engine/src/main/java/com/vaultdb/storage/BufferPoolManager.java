package com.vaultdb.storage;

import java.io.Closeable;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Thread-safe LRU Buffer Pool that caches disk pages in memory
 * and flushes dirty pages upon eviction or explicit flush.
 */
public final class BufferPoolManager implements Closeable {
    private final DiskManager diskManager;
    private final int maxPages;
    private final LinkedHashMap<Integer, Page> lruCache;
    private long cacheHits;
    private long cacheMisses;

    public BufferPoolManager(DiskManager diskManager, int maxPages) {
        this.diskManager = diskManager;
        this.maxPages = maxPages;
        this.lruCache = new LinkedHashMap<>(maxPages, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Integer, Page> eldest) {
                if (size() > BufferPoolManager.this.maxPages) {
                    Page evicted = eldest.getValue();
                    if (evicted.isDirty()) {
                        diskManager.writePage(evicted);
                    }
                    return true;
                }
                return false;
            }
        };
    }

    public synchronized Page fetchPage(int pageId) {
        Page cached = lruCache.get(pageId);
        if (cached != null) {
            cacheHits++;
            return cached;
        }
        cacheMisses++;
        Page loaded = diskManager.readPage(pageId);
        lruCache.put(pageId, loaded);
        return loaded;
    }

    public synchronized Page newPage() {
        int pageId = diskManager.allocatePage();
        Page page = new Page(pageId, diskManager.getPageSize());
        lruCache.put(pageId, page);
        return page;
    }

    public synchronized int getPageCount() {
        return diskManager.getPageCount();
    }

    public synchronized void flushAll() {
        for (Page page : lruCache.values()) {
            if (page.isDirty()) {
                diskManager.writePage(page);
            }
        }
        diskManager.sync();
    }

    public synchronized long getCacheHits() {
        return cacheHits;
    }

    public synchronized long getCacheMisses() {
        return cacheMisses;
    }

    @Override
    public synchronized void close() throws IOException {
        flushAll();
        lruCache.clear();
        diskManager.close();
    }
}
