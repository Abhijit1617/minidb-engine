package com.vaultdb.model;

import java.util.Objects;

public final class RecordId implements Comparable<RecordId> {
    private final int pageId;
    private final int slotId;

    public RecordId(int pageId, int slotId) {
        this.pageId = pageId;
        this.slotId = slotId;
    }

    public int getPageId() {
        return pageId;
    }

    public int getSlotId() {
        return slotId;
    }

    @Override
    public int compareTo(RecordId other) {
        int cmp = Integer.compare(this.pageId, other.pageId);
        return (cmp != 0) ? cmp : Integer.compare(this.slotId, other.slotId);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RecordId that)) return false;
        return pageId == that.pageId && slotId == that.slotId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(pageId, slotId);
    }

    @Override
    public String toString() {
        return "RecordId{page=" + pageId + ", slot=" + slotId + "}";
    }
}
