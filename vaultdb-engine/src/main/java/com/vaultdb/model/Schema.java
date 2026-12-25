package com.vaultdb.model;

import com.vaultdb.engine.SchemaValidationException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class Schema {
    private final String tableName;
    private final Map<String, FieldDefinition> fields;
    private final Set<String> indexedFields;

    private Schema(String tableName, Map<String, FieldDefinition> fields, Set<String> indexedFields) {
        this.tableName = tableName;
        this.fields = Collections.unmodifiableMap(fields);
        this.indexedFields = Collections.unmodifiableSet(indexedFields);
    }

    public String getTableName() {
        return tableName;
    }

    public Map<String, FieldDefinition> getFields() {
        return fields;
    }

    public Set<String> getIndexedFields() {
        return indexedFields;
    }

    public void validateAndNormalize(Document doc) {
        for (Map.Entry<String, FieldDefinition> entry : fields.entrySet()) {
            String name = entry.getKey();
            FieldDefinition def = entry.getValue();
            Object value = doc.get(name);

            if (value == null) {
                if (def.required()) {
                    throw new SchemaValidationException(
                            "Required field '" + name + "' is missing in table '" + tableName + "'");
                }
                continue;
            }
            if (!def.type().isValidValue(value)) {
                throw new SchemaValidationException(
                        "Field '" + name + "' expects " + def.type() + " but got " + value.getClass().getSimpleName());
            }
            doc.put(name, def.type().normalize(value));
        }

        for (String key : doc.fieldNames()) {
            if (!fields.containsKey(key)) {
                throw new SchemaValidationException(
                        "Unknown field '" + key + "' in table '" + tableName + "'");
            }
        }
    }

    public static Builder builder(String tableName) {
        return new Builder(tableName);
    }

    public record FieldDefinition(String name, FieldType type, boolean required, boolean indexed) {}

    public static final class Builder {
        private final String tableName;
        private final Map<String, FieldDefinition> fields = new LinkedHashMap<>();
        private final Set<String> indexedFields = new LinkedHashSet<>();

        private Builder(String tableName) {
            if (tableName == null || tableName.isBlank()) {
                throw new IllegalArgumentException("tableName cannot be blank");
            }
            this.tableName = tableName.trim();
        }

        public Builder field(String name, FieldType type, boolean required, boolean indexed) {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Field name cannot be blank");
            }
            fields.put(name, new FieldDefinition(name, type, required, indexed));
            if (indexed) {
                indexedFields.add(name);
            }
            return this;
        }

        public Builder field(String name, FieldType type) {
            return field(name, type, false, false);
        }

        public Builder indexedField(String name, FieldType type, boolean required) {
            return field(name, type, required, true);
        }

        public Schema build() {
            return new Schema(tableName, fields, indexedFields);
        }
    }
}
