package com.vaultdb.query;

import com.vaultdb.index.SecondaryIndex;
import com.vaultdb.model.Document;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Index-aware query planner and executor.
 * Uses secondary indexes when available; falls back to full scan otherwise.
 */
public final class QueryExecutor {

    private QueryExecutor() {}

    public static List<Document> execute(
            Query query,
            Map<String, SecondaryIndex> secondaryIndexes,
            Function<Long, Document> fetchById,
            Supplier<List<Document>> fullScanSupplier) {

        List<Document> candidates = null;

        // 1. Try index scan using any indexed condition
        for (Query.Condition cond : query.getConditions()) {
            SecondaryIndex idx = secondaryIndexes.get(cond.field());
            if (idx != null) {
                Set<Long> matchedIds = idx.lookup(cond.operator(), cond.value());
                if (matchedIds != null) {
                    candidates = new ArrayList<>(matchedIds.size());
                    for (Long id : matchedIds) {
                        Document doc = fetchById.apply(id);
                        if (doc != null) {
                            candidates.add(doc);
                        }
                    }
                    break;
                }
            }
        }

        // 2. Fall back to full table scan if no index was applicable
        if (candidates == null) {
            candidates = fullScanSupplier.get();
        }

        // 3. Apply all conditions
        List<Document> filtered = new ArrayList<>();
        for (Document doc : candidates) {
            if (matchesAll(doc, query.getConditions())) {
                filtered.add(doc);
            }
        }

        // 4. Optional sorting
        if (query.getSortField() != null) {
            String sortField = query.getSortField();
            Comparator<Document> comparator = (a, b) -> compareValues(a.get(sortField), b.get(sortField));
            if (!query.isAscending()) {
                comparator = comparator.reversed();
            }
            filtered.sort(comparator);
        }

        // 5. Offset and limit
        int start = Math.min(query.getOffset(), filtered.size());
        int end = (query.getLimit() == Integer.MAX_VALUE)
                ? filtered.size()
                : Math.min(start + query.getLimit(), filtered.size());
        return new ArrayList<>(filtered.subList(start, end));
    }

    private static boolean matchesAll(Document doc, List<Query.Condition> conditions) {
        for (Query.Condition cond : conditions) {
            if (!matches(doc.get(cond.field()), cond.operator(), cond.value())) {
                return false;
            }
        }
        return true;
    }

    private static boolean matches(Object actual, Operator op, Object expected) {
        if (op == Operator.EQ) {
            return Objects.equals(normalizeNumber(actual), normalizeNumber(expected));
        }
        if (op == Operator.NEQ) {
            return !Objects.equals(normalizeNumber(actual), normalizeNumber(expected));
        }
        if (actual == null || expected == null) {
            return false;
        }
        if (op == Operator.CONTAINS) {
            return actual.toString().toLowerCase().contains(expected.toString().toLowerCase());
        }
        int cmp = compareValues(actual, expected);
        return switch (op) {
            case GT -> cmp > 0;
            case GTE -> cmp >= 0;
            case LT -> cmp < 0;
            case LTE -> cmp <= 0;
            default -> false;
        };
    }

    private static Object normalizeNumber(Object value) {
        if (value instanceof Integer i) {
            return i.longValue();
        }
        return value;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int compareValues(Object a, Object b) {
        if (a == null && b == null) return 0;
        if (a == null) return -1;
        if (b == null) return 1;
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue());
        }
        if (a instanceof Comparable ca && a.getClass().isInstance(b)) {
            return ca.compareTo(b);
        }
        return a.toString().compareTo(b.toString());
    }
}
