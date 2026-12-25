package com.vaultdb.storage;

import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * Fixed-size slotted disk page.
 * Layout:
 * [0..3]   int pageId
 * [4..7]   int slotCount
 * [8..11]  int freeSpaceEnd (grows downward from pageSize)
 * [12..]   Slot directory: each slot is 8 bytes (int offset, int length). length == -1 means deleted.
 * [...pageSize] Record payloads stored from bottom of page upward.
 */
public final class Page {
    public static final int HEADER_SIZE = 12;
    public static final int SLOT_SIZE = 8;

    private final int pageId;
    private final byte[] data;
    private boolean dirty;

    public Page(int pageId, int pageSize) {
        this.pageId = pageId;
        this.data = new byte[pageSize];
        ByteBuffer buf = ByteBuffer.wrap(this.data);
        buf.putInt(0, pageId);
        buf.putInt(4, 0);
        buf.putInt(8, pageSize);
        this.dirty = true;
    }

    public Page(int pageId, byte[] existingData) {
        this.pageId = pageId;
        this.data = Arrays.copyOf(existingData, existingData.length);
        this.dirty = false;
    }

    public int getPageId() {
        return pageId;
    }

    public byte[] getRawData() {
        return data;
    }

    public boolean isDirty() {
        return dirty;
    }

    public void markClean() {
        this.dirty = false;
    }

    public void markDirty() {
        this.dirty = true;
    }

    public int getSlotCount() {
        return ByteBuffer.wrap(data).getInt(4);
    }

    private void setSlotCount(int count) {
        ByteBuffer.wrap(data).putInt(4, count);
    }

    private int getFreeSpaceEnd() {
        return ByteBuffer.wrap(data).getInt(8);
    }

    private void setFreeSpaceEnd(int end) {
        ByteBuffer.wrap(data).putInt(8, end);
    }

    public int getFreeSpace() {
        int slotDirEnd = HEADER_SIZE + getSlotCount() * SLOT_SIZE;
        return getFreeSpaceEnd() - slotDirEnd;
    }

    /**
     * Inserts record bytes and returns the assigned slotId, or -1 if insufficient space.
     */
    public int insertRecord(byte[] recordBytes) {
        int needed = recordBytes.length + SLOT_SIZE;
        if (getFreeSpace() < needed) {
            return -1;
        }
        int slotCount = getSlotCount();
        int newEnd = getFreeSpaceEnd() - recordBytes.length;

        System.arraycopy(recordBytes, 0, data, newEnd, recordBytes.length);

        int slotPos = HEADER_SIZE + slotCount * SLOT_SIZE;
        ByteBuffer buf = ByteBuffer.wrap(data);
        buf.putInt(slotPos, newEnd);
        buf.putInt(slotPos + 4, recordBytes.length);

        setSlotCount(slotCount + 1);
        setFreeSpaceEnd(newEnd);
        this.dirty = true;
        return slotCount;
    }

    public byte[] readRecord(int slotId) {
        int slotCount = getSlotCount();
        if (slotId < 0 || slotId >= slotCount) {
            return null;
        }
        int slotPos = HEADER_SIZE + slotId * SLOT_SIZE;
        ByteBuffer buf = ByteBuffer.wrap(data);
        int offset = buf.getInt(slotPos);
        int length = buf.getInt(slotPos + 4);
        if (length < 0) {
            return null;
        }
        return Arrays.copyOfRange(data, offset, offset + length);
    }

    public boolean deleteRecord(int slotId) {
        int slotCount = getSlotCount();
        if (slotId < 0 || slotId >= slotCount) {
            return false;
        }
        int slotPos = HEADER_SIZE + slotId * SLOT_SIZE;
        ByteBuffer buf = ByteBuffer.wrap(data);
        int length = buf.getInt(slotPos + 4);
        if (length < 0) {
            return false;
        }
        buf.putInt(slotPos + 4, -1);
        this.dirty = true;
        return true;
    }
}
