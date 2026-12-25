package com.vaultdb.storage;

import com.vaultdb.engine.StorageException;

import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;

/**
 * Append-only Write-Ahead Log with CRC32 checksums for crash recovery.
 */
public final class WriteAheadLog implements Closeable {

    public enum OpType {
        INSERT((byte) 1),
        UPDATE((byte) 2),
        DELETE((byte) 3);

        private final byte code;

        OpType(byte code) {
            this.code = code;
        }

        public byte getCode() {
            return code;
        }

        public static OpType fromCode(byte code) {
            for (OpType op : values()) {
                if (op.code == code) return op;
            }
            throw new IllegalArgumentException("Unknown WAL OpType: " + code);
        }
    }

    public record LogEntry(OpType opType, String tableName, long docId, byte[] payload) {}

    private final Path walPath;
    private DataOutputStream out;

    public WriteAheadLog(Path walPath) {
        this.walPath = walPath;
        try {
            if (walPath.getParent() != null) {
                Files.createDirectories(walPath.getParent());
            }
            this.out = new DataOutputStream(new FileOutputStream(walPath.toFile(), true));
        } catch (IOException e) {
            throw new StorageException("Failed to initialize WAL at " + walPath, e);
        }
    }

    public synchronized void append(OpType opType, String tableName, long docId, byte[] payload) {
        try {
            byte[] tableBytes = tableName.getBytes(StandardCharsets.UTF_8);
            byte[] safePayload = (payload == null) ? new byte[0] : payload;

            CRC32 crc = new CRC32();
            crc.update(opType.getCode());
            crc.update(tableBytes);
            crc.update(Long.toString(docId).getBytes(StandardCharsets.UTF_8));
            crc.update(safePayload);

            out.writeByte(opType.getCode());
            out.writeShort(tableBytes.length);
            out.write(tableBytes);
            out.writeLong(docId);
            out.writeInt(safePayload.length);
            out.write(safePayload);
            out.writeLong(crc.getValue());
            out.flush();
        } catch (IOException e) {
            throw new StorageException("Failed to append WAL entry", e);
        }
    }

    public synchronized List<LogEntry> readAllEntries() {
        List<LogEntry> entries = new ArrayList<>();
        if (!Files.exists(walPath)) {
            return entries;
        }
        try (DataInputStream in = new DataInputStream(new FileInputStream(walPath.toFile()))) {
            while (true) {
                byte opCode;
                try {
                    opCode = in.readByte();
                } catch (EOFException eof) {
                    break;
                }
                OpType opType = OpType.fromCode(opCode);
                int tableLen = in.readUnsignedShort();
                byte[] tableBytes = in.readNBytes(tableLen);
                String tableName = new String(tableBytes, StandardCharsets.UTF_8);
                long docId = in.readLong();
                int payloadLen = in.readInt();
                byte[] payload = in.readNBytes(payloadLen);
                long storedCrc = in.readLong();

                CRC32 crc = new CRC32();
                crc.update(opCode);
                crc.update(tableBytes);
                crc.update(Long.toString(docId).getBytes(StandardCharsets.UTF_8));
                crc.update(payload);

                if (crc.getValue() != storedCrc) {
                    // Corrupted tail record from an incomplete crash write; stop replay safely.
                    break;
                }
                entries.add(new LogEntry(opType, tableName, docId, payload));
            }
        } catch (IOException e) {
            throw new StorageException("Failed to read WAL entries", e);
        }
        return entries;
    }

    public synchronized void truncate() {
        try {
            out.close();
            Files.deleteIfExists(walPath);
            this.out = new DataOutputStream(new FileOutputStream(walPath.toFile(), false));
        } catch (IOException e) {
            throw new StorageException("Failed to truncate WAL", e);
        }
    }

    @Override
    public synchronized void close() throws IOException {
        if (out != null) {
            out.flush();
            out.close();
        }
    }
}
