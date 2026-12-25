package com.vaultdb.storage;

import com.vaultdb.engine.StorageException;

import java.io.Closeable;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;

public final class DiskManager implements Closeable {
    private final Path filePath;
    private final int pageSize;
    private final RandomAccessFile file;
    private int pageCount;

    public DiskManager(Path filePath, int pageSize) {
        this.filePath = filePath;
        this.pageSize = pageSize;
        try {
            if (filePath.getParent() != null) {
                Files.createDirectories(filePath.getParent());
            }
            this.file = new RandomAccessFile(filePath.toFile(), "rw");
            long fileLen = this.file.length();
            this.pageCount = (int) (fileLen / pageSize);
        } catch (IOException e) {
            throw new StorageException("Failed to open data file: " + filePath, e);
        }
    }

    public synchronized int getPageCount() {
        return pageCount;
    }

    public int getPageSize() {
        return pageSize;
    }

    public Path getFilePath() {
        return filePath;
    }

    public synchronized int allocatePage() {
        int newPageId = pageCount++;
        Page blank = new Page(newPageId, pageSize);
        writePage(blank);
        return newPageId;
    }

    public synchronized Page readPage(int pageId) {
        if (pageId < 0 || pageId >= pageCount) {
            throw new StorageException("Invalid pageId " + pageId + " (total pages: " + pageCount + ")");
        }
        try {
            byte[] buffer = new byte[pageSize];
            file.seek((long) pageId * pageSize);
            file.readFully(buffer);
            return new Page(pageId, buffer);
        } catch (IOException e) {
            throw new StorageException("Failed to read page " + pageId, e);
        }
    }

    public synchronized void writePage(Page page) {
        try {
            file.seek((long) page.getPageId() * pageSize);
            file.write(page.getRawData());
            page.markClean();
        } catch (IOException e) {
            throw new StorageException("Failed to write page " + page.getPageId(), e);
        }
    }

    public synchronized void sync() {
        try {
            file.getFD().sync();
        } catch (IOException e) {
            throw new StorageException("Failed to sync data file: " + filePath, e);
        }
    }

    @Override
    public synchronized void close() throws IOException {
        file.close();
    }
}
