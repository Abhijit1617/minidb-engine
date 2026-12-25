package com.vaultdb.index;

import com.vaultdb.query.Operator;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class SecondaryIndex {
    private final String fieldName;
    private final BPlusTree<IndexKey, Set<Long>> tree;

    public SecondaryIndex(String fieldName, int order) {
        this.fieldName = fieldName;
        this.tree = new BPlusTree<>(order);
    }

    public String getFieldName() {
        return fieldName;
    }

    public void add(Object value, long docId) {
        if (!(value instanceof Comparable<?> comp)) {
            return;
        }
        IndexKey key = new IndexKey(comp);
        Set<Long> ids = tree.get(key);
        if (ids == null) {
            ids = new LinkedHashSet<>();
            tree.put(key, ids);
        }
        ids.add(docId);
    }

    public void remove(Object value, long docId) {
        if (!(value instanceof Comparable<?> comp)) {
            return;
        }
        IndexKey key = new IndexKey(comp);
        Set<Long> ids = tree.get(key);
        if (ids != null) {
            ids.remove(docId);
            if (ids.isEmpty()) {
                tree.remove(key);
            }
        }
    }

    public Set<Long> lookup(Operator operator, Object value) {
        if (!(value instanceof Comparable<?> comp)) {
            return Collections.emptySet();
        }
        IndexKey key = new IndexKey(comp);
        Set<Long> result = new LinkedHashSet<>();
        switch (operator) {
            case EQ -> {
                Set<Long> ids = tree.get(key);
                if (ids != null) result.addAll(ids);
            }
            case GT -> collectSets(tree.rangeQuery(key, false, null, true), result);
            case GTE -> collectSets(tree.rangeQuery(key, true, null, true), result);
            case LT -> collectSets(tree.rangeQuery(null, true, key, false), result);
            case LTE -> collectSets(tree.rangeQuery(null, true, key, true), result);
            default -> {
                return null;
            }
        }
        return result;
    }

    private void collectSets(List<Set<Long>> sets, Set<Long> out) {
        for (Set<Long> s : sets) {
            out.addAll(s);
        }
    }

    private record IndexKey(Comparable<?> value) implements Comparable<IndexKey> {
        @SuppressWarnings({"rawtypes", "unchecked"})
        @Override
        public int compareTo(IndexKey other) {
            if (this.value instanceof Number a && other.value instanceof Number b) {
                return Double.compare(a.doubleValue(), b.doubleValue());
            }
            if (this.value.getClass().isInstance(other.value)) {
                return ((Comparable) this.value).compareTo(other.value);
            }
            return this.value.toString().compareTo(other.value.toString());
        }
    }
}
