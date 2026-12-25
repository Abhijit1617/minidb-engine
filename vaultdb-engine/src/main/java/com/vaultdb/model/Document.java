package com.vaultdb.model;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class Document {
    private static final byte TYPE_NULL = 0;

    private long id;
    private final Map<String, Object> fields;

    public Document() {
        this(0L, new LinkedHashMap<>());
    }

    public Document(long id, Map<String, Object> fields) {
        this.id = id;
        this.fields = new LinkedHashMap<>(fields);
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public Document put(String key, Object value) {
        fields.put(key, value);
        return this;
    }

    public Object get(String key) {
        return fields.get(key);
    }

    public String getString(String key) {
        Object v = fields.get(key);
        return v == null ? null : v.toString();
    }

    public Integer getInt(String key) {
        Object v = fields.get(key);
        return (v instanceof Number n) ? n.intValue() : null;
    }

    public Long getLong(String key) {
        Object v = fields.get(key);
        return (v instanceof Number n) ? n.longValue() : null;
    }

    public Double getDouble(String key) {
        Object v = fields.get(key);
        return (v instanceof Number n) ? n.doubleValue() : null;
    }

    public Boolean getBoolean(String key) {
        Object v = fields.get(key);
        return (v instanceof Boolean b) ? b : null;
    }

    public Set<String> fieldNames() {
        return Collections.unmodifiableSet(fields.keySet());
    }

    public Map<String, Object> asMap() {
        return Collections.unmodifiableMap(fields);
    }

    public Document copy() {
        return new Document(this.id, this.fields);
    }

    public byte[] toBytes() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(baos)) {
            out.writeLong(id);
            out.writeInt(fields.size());
            for (Map.Entry<String, Object> entry : fields.entrySet()) {
                byte[] keyBytes = entry.getKey().getBytes(StandardCharsets.UTF_8);
                out.writeShort(keyBytes.length);
                out.write(keyBytes);

                Object val = entry.getValue();
                if (val == null) {
                    out.writeByte(TYPE_NULL);
                } else if (val instanceof Long l) {
                    out.writeByte(FieldType.LONG.getCode());
                    out.writeLong(l);
                } else if (val instanceof Integer i) {
                    out.writeByte(FieldType.INT.getCode());
                    out.writeInt(i);
                } else if (val instanceof Double d) {
                    out.writeByte(FieldType.DOUBLE.getCode());
                    out.writeDouble(d);
                } else if (val instanceof Boolean b) {
                    out.writeByte(FieldType.BOOLEAN.getCode());
                    out.writeBoolean(b);
                } else if (val instanceof String s) {
                    out.writeByte(FieldType.STRING.getCode());
                    byte[] valBytes = s.getBytes(StandardCharsets.UTF_8);
                    out.writeInt(valBytes.length);
                    out.write(valBytes);
                } else {
                    throw new IOException("Unsupported field value type: " + val.getClass().getName());
                }
            }
        }
        return baos.toByteArray();
    }

    public static Document fromBytes(byte[] bytes) throws IOException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            long id = in.readLong();
            int count = in.readInt();
            Map<String, Object> map = new LinkedHashMap<>();
            for (int i = 0; i < count; i++) {
                int keyLen = in.readUnsignedShort();
                byte[] keyBytes = in.readNBytes(keyLen);
                String key = new String(keyBytes, StandardCharsets.UTF_8);

                byte typeCode = in.readByte();
                Object val;
                if (typeCode == TYPE_NULL) {
                    val = null;
                } else {
                    FieldType type = FieldType.fromCode(typeCode);
                    val = switch (type) {
                        case LONG -> in.readLong();
                        case INT -> in.readInt();
                        case DOUBLE -> in.readDouble();
                        case BOOLEAN -> in.readBoolean();
                        case STRING -> {
                            int strLen = in.readInt();
                            yield new String(in.readNBytes(strLen), StandardCharsets.UTF_8);
                        }
                    };
                }
                map.put(key, val);
            }
            return new Document(id, map);
        }
    }

    @Override
    public String toString() {
        return "Document{id=" + id + ", fields=" + fields + "}";
    }
}
