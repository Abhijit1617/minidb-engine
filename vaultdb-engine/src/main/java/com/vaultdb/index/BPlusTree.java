package com.vaultdb.index;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Generic order-configurable B+Tree index with linked leaf nodes
 * supporting O(log n) point lookups and fast ordered range queries.
 */
public final class BPlusTree<K extends Comparable<K>, V> {
    private final int maxKeys;
    private Node<K, V> root;
    private int size;

    public BPlusTree(int order) {
        if (order < 4) {
            throw new IllegalArgumentException("B+Tree order must be at least 4");
        }
        this.maxKeys = order - 1;
        this.root = new LeafNode<>();
        this.size = 0;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public V get(K key) {
        LeafNode<K, V> leaf = findLeaf(key);
        int idx = Collections.binarySearch(leaf.keys, key);
        return idx >= 0 ? leaf.values.get(idx) : null;
    }

    public boolean containsKey(K key) {
        return get(key) != null;
    }

    public void put(K key, V value) {
        SplitResult<K, V> split = insertInternal(root, key, value);
        if (split != null) {
            InternalNode<K, V> newRoot = new InternalNode<>();
            newRoot.keys.add(split.promotedKey);
            newRoot.children.add(root);
            newRoot.children.add(split.rightNode);
            root = newRoot;
        }
    }

    public V remove(K key) {
        LeafNode<K, V> leaf = findLeaf(key);
        int idx = Collections.binarySearch(leaf.keys, key);
        if (idx < 0) {
            return null;
        }
        V removed = leaf.values.remove(idx);
        leaf.keys.remove(idx);
        size--;
        return removed;
    }

    public List<V> rangeQuery(K minKey, boolean includeMin, K maxKey, boolean includeMax) {
        List<V> results = new ArrayList<>();
        LeafNode<K, V> leaf = (minKey == null) ? findFirstLeaf() : findLeaf(minKey);

        while (leaf != null) {
            for (int i = 0; i < leaf.keys.size(); i++) {
                K k = leaf.keys.get(i);
                if (minKey != null) {
                    int cmpMin = k.compareTo(minKey);
                    if (cmpMin < 0 || (cmpMin == 0 && !includeMin)) {
                        continue;
                    }
                }
                if (maxKey != null) {
                    int cmpMax = k.compareTo(maxKey);
                    if (cmpMax > 0 || (cmpMax == 0 && !includeMax)) {
                        return results;
                    }
                }
                results.add(leaf.values.get(i));
            }
            leaf = leaf.next;
        }
        return results;
    }

    public List<V> scanAll() {
        return rangeQuery(null, true, null, true);
    }

    private SplitResult<K, V> insertInternal(Node<K, V> node, K key, V value) {
        if (node instanceof LeafNode<K, V> leaf) {
            int idx = Collections.binarySearch(leaf.keys, key);
            if (idx >= 0) {
                leaf.values.set(idx, value);
                return null;
            }
            int insertPos = -(idx + 1);
            leaf.keys.add(insertPos, key);
            leaf.values.add(insertPos, value);
            size++;

            if (leaf.keys.size() > maxKeys) {
                return splitLeaf(leaf);
            }
            return null;
        }

        InternalNode<K, V> internal = (InternalNode<K, V>) node;
        int childIdx = findChildIndex(internal, key);
        SplitResult<K, V> childSplit = insertInternal(internal.children.get(childIdx), key, value);
        if (childSplit == null) {
            return null;
        }

        internal.keys.add(childIdx, childSplit.promotedKey);
        internal.children.add(childIdx + 1, childSplit.rightNode);

        if (internal.keys.size() > maxKeys) {
            return splitInternal(internal);
        }
        return null;
    }

    private SplitResult<K, V> splitLeaf(LeafNode<K, V> left) {
        int mid = left.keys.size() / 2;
        LeafNode<K, V> right = new LeafNode<>();
        right.keys.addAll(left.keys.subList(mid, left.keys.size()));
        right.values.addAll(left.values.subList(mid, left.values.size()));

        left.keys.subList(mid, left.keys.size()).clear();
        left.values.subList(mid, left.values.size()).clear();

        right.next = left.next;
        left.next = right;

        return new SplitResult<>(right.keys.get(0), right);
    }

    private SplitResult<K, V> splitInternal(InternalNode<K, V> left) {
        int mid = left.keys.size() / 2;
        K promoted = left.keys.get(mid);

        InternalNode<K, V> right = new InternalNode<>();
        right.keys.addAll(left.keys.subList(mid + 1, left.keys.size()));
        right.children.addAll(left.children.subList(mid + 1, left.children.size()));

        left.keys.subList(mid, left.keys.size()).clear();
        left.children.subList(mid + 1, left.children.size()).clear();

        return new SplitResult<>(promoted, right);
    }

    private LeafNode<K, V> findLeaf(K key) {
        Node<K, V> current = root;
        while (current instanceof InternalNode<K, V> internal) {
            int idx = findChildIndex(internal, key);
            current = internal.children.get(idx);
        }
        return (LeafNode<K, V>) current;
    }

    private LeafNode<K, V> findFirstLeaf() {
        Node<K, V> current = root;
        while (current instanceof InternalNode<K, V> internal) {
            current = internal.children.get(0);
        }
        return (LeafNode<K, V>) current;
    }

    private int findChildIndex(InternalNode<K, V> internal, K key) {
        int i = 0;
        while (i < internal.keys.size() && key.compareTo(internal.keys.get(i)) >= 0) {
            i++;
        }
        return i;
    }

    private abstract static class Node<K, V> {
        final List<K> keys = new ArrayList<>();
    }

    private static final class InternalNode<K, V> extends Node<K, V> {
        final List<Node<K, V>> children = new ArrayList<>();
    }

    private static final class LeafNode<K, V> extends Node<K, V> {
        final List<V> values = new ArrayList<>();
        LeafNode<K, V> next;
    }

    private record SplitResult<K, V>(K promotedKey, Node<K, V> rightNode) {}
}
