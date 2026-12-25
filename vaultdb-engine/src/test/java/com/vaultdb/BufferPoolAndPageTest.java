package com.vaultdb;

import com.vaultdb.storage.BufferPoolManager;
import com.vaultdb.storage.DiskManager;
import com.vaultdb.storage.Page;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BufferPoolAndPageTest {

    @Test
    void testSlottedPagePersistenceAndLruEviction(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("pages.vdb");

        try (DiskManager dm = new DiskManager(dbFile, 1024);
             BufferPoolManager pool = new BufferPoolManager(dm, 2)) {

            Page p0 = pool.newPage();
            int s0 = p0.insertRecord("hello-page-0".getBytes(StandardCharsets.UTF_8));
            assertEquals(0, s0);

            Page p1 = pool.newPage();
            p1.insertRecord("hello-page-1".getBytes(StandardCharsets.UTF_8));

            // Creating a 3rd page evicts p0 (LRU) and writes it to disk
            Page p2 = pool.newPage();
            p2.insertRecord("hello-page-2".getBytes(StandardCharsets.UTF_8));

            Page reloadedP0 = pool.fetchPage(0);
            assertEquals("hello-page-0", new String(reloadedP0.readRecord(0), StandardCharsets.UTF_8));

            assertTrue(reloadedP0.deleteRecord(0));
            assertNull(reloadedP0.readRecord(0));
        }
    }
}
