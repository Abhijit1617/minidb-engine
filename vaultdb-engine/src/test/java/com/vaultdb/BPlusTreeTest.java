package com.vaultdb;

import com.vaultdb.index.BPlusTree;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BPlusTreeTest {

    @Test
    void testInsertLookupSplitAndRangeQuery() {
        BPlusTree<Integer, String> tree = new BPlusTree<>(4);
        for (int i = 1; i <= 50; i++) {
            tree.put(i, "val-" + i);
        }

        assertEquals(50, tree.size());
        assertEquals("val-1", tree.get(1));
        assertEquals("val-25", tree.get(25));
        assertEquals("val-50", tree.get(50));
        assertNull(tree.get(999));

        List<String> range = tree.rangeQuery(10, true, 15, true);
        assertEquals(6, range.size());
        assertEquals("val-10", range.get(0));
        assertEquals("val-15", range.get(5));
    }

    @Test
    void testDeleteKey() {
        BPlusTree<Integer, String> tree = new BPlusTree<>(4);
        tree.put(10, "ten");
        tree.put(20, "twenty");
        tree.put(30, "thirty");

        assertEquals("twenty", tree.remove(20));
        assertNull(tree.get(20));
        assertEquals(2, tree.size());
    }
}
