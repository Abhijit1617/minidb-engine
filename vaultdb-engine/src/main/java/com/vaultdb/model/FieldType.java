package com.vaultdb.model;

public enum FieldType {
    LONG((byte) 1),
    INT((byte) 2),
    DOUBLE((byte) 3),
    BOOLEAN((byte) 4),
    STRING((byte) 5);

    private final byte code;

    FieldType(byte code) {
        this.code = code;
    }

    public byte getCode() {
        return code;
    }

    public static FieldType fromCode(byte code) {
        for (FieldType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown FieldType code: " + code);
    }

    public boolean isValidValue(Object value) {
        if (value == null) {
            return true;
        }
        return switch (this) {
            case LONG -> value instanceof Long || value instanceof Integer;
            case INT -> value instanceof Integer;
            case DOUBLE -> value instanceof Double || value instanceof Float || value instanceof Integer;
            case BOOLEAN -> value instanceof Boolean;
            case STRING -> value instanceof String;
        };
    }

    public Object normalize(Object value) {
        if (value == null) {
            return null;
        }
        return switch (this) {
            case LONG -> (value instanceof Integer i) ? i.longValue() : value;
            case DOUBLE -> (value instanceof Number n) ? n.doubleValue() : value;
            default -> value;
        };
    }
}
