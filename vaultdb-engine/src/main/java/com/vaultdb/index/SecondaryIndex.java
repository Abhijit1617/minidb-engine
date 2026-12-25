package com.vaultdb.index;

import com.vaultdb.query.Operator;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Non-unique secondary index backed by a B+Tree mapping field values
 * to sets of primary document IDs.
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public final class SecondaryIndex {
    private final String fieldName;
    private final BPlusTree<Comparable, Set<Long>> tree;

    public SecondaryIndex(String fieldName, int order) {
        this.fieldName = fieldName;
        this.tree = new BPlusTree<>(order);
    }

    public String getFieldName() {
        return fieldName;
    }

    public void add(Object value, long docId) {
        if (!(value instanceof Comparable comp)) {
            return;
        }
        Set<Long> ids = tree.get(comp);
        if (ids == null) {
            ids = new LinkedHashSet<>();
            tree.put(comp, ids);
        }
        ids.add(docId);
    }

    public void remove(Object value, long docId) {
        if (!(value instanceof Comparable comp)) {
            return;
        }
        Set<Long> ids = tree.get(comp);
        if (ids != null) {
            ids.remove(docId);
            if (ids.isEmpty()) {
                tree.remove(comp);
            }
        }
    }

    public Set<Long> lookup(Operator operator, Object value) {
        if (!(value instanceof Comparable comp)) {
            return Collections.emptySet();
        }
        Set<Long> result = new LinkedHashSet<>();
        switch (operator) {
            case EQ -> {
                Set<Long> ids = tree.get(comp);
                if (ids != null) result.addAll(ids);
            }
            case GT -> collectSets(tree.rangeQuery(comp, false, null, true), result);
            case GTE -> collectSets(tree.rangeQuery(comp, true, null, true), result);
            case LT -> collectSets(tree.rangeQuery(null, true, comp, false), result);
            case LTE -> collectSets(tree.rangeQuery(null, true, comp, true), result);
            default -> {
                return null; // Not index-supported (e.g., NEQ, CONTAINS) -> fall back to scan
            }
        }
        return result;
    }

    private void collectSets(List<Set<Long>> sets, Set<Long> out) {
        for (Set<Long> s : sets) {
            out.addAll(s);
        }
    }
}
