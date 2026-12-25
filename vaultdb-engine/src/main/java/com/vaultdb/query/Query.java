package com.vaultdb.query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Fluent query specification supporting multiple AND conditions, sorting, offset, and limit.
 */
public final class Query {
    public record Condition(String field, Operator operator, Object value) {}

    private final List<Condition> conditions = new ArrayList<>();
    private String sortField;
    private boolean ascending = true;
    private int offset = 0;
    private int limit = Integer.MAX_VALUE;

    private Query() {}

    public static Query all() {
        return new Query();
    }

    public static Query where(String field, Operator operator, Object value) {
        return new Query().and(field, operator, value);
    }

    public Query and(String field, Operator operator, Object value) {
        conditions.add(new Condition(field, operator, value));
        return this;
    }

    public Query sortBy(String field, boolean ascending) {
        this.sortField = field;
        this.ascending = ascending;
        return this;
    }

    public Query offset(int offset) {
        if (offset < 0) {
            throw new IllegalArgumentException("offset cannot be negative");
        }
        this.offset = offset;
        return this;
    }

    public Query limit(int limit) {
        if (limit < 0) {
            throw new IllegalArgumentException("limit cannot be negative");
        }
        this.limit = limit;
        return this;
    }

    public List<Condition> getConditions() {
        return Collections.unmodifiableList(conditions);
    }

    public String getSortField() {
        return sortField;
    }

    public boolean isAscending() {
        return ascending;
    }

    public int getOffset() {
        return offset;
    }

    public int getLimit() {
        return limit;
    }
}
