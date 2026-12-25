package com.vaultdb;

import com.vaultdb.config.VaultConfig;
import com.vaultdb.engine.SchemaValidationException;
import com.vaultdb.engine.Table;
import com.vaultdb.engine.VaultDatabase;
import com.vaultdb.model.Document;
import com.vaultdb.model.FieldType;
import com.vaultdb.model.Schema;
import com.vaultdb.query.Operator;
import com.vaultdb.query.Query;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VaultDatabaseTest {

    private Schema userSchema() {
        return Schema.builder("users")
                .field("name", FieldType.STRING, true, false)
                .indexedField("skill", FieldType.STRING, true)
                .indexedField("score", FieldType.INT, true)
                .build();
    }

    @Test
    void testCrudPersistenceAndIndexedQueries(@TempDir Path tempDir) throws Exception {
        VaultConfig config = VaultConfig.builder(tempDir).build();

        try (VaultDatabase db = VaultDatabase.open(config)) {
            Table users = db.openTable(userSchema());
            Document d1 = users.insert(new Document().put("name", "Rohan").put("skill", "Java").put("score", 90));
            Document d2 = users.insert(new Document().put("name", "Priya").put("skill", "Python").put("score", 95));
            Document d3 = users.insert(new Document().put("name", "Vikram").put("skill", "Java").put("score", 80));

            assertEquals(3, users.count());

            List<Document> javaUsers = users.find(Query.where("skill", Operator.EQ, "Java").sortBy("score", false));
            assertEquals(2, javaUsers.size());
            assertEquals("Rohan", javaUsers.get(0).getString("name"));

            assertTrue(users.update(d3.getId(), new Document().put("name", "Vikram").put("skill", "Java").put("score", 98)));
            assertTrue(users.delete(d2.getId()));
            assertEquals(2, users.count());
            assertEquals(98, users.findById(d3.getId()).orElseThrow().getInt("score"));
            assertTrue(users.findById(d1.getId()).isPresent());
        }

        // Reopen database to verify disk persistence
        try (VaultDatabase reopened = VaultDatabase.open(config)) {
            Table users = reopened.openTable(userSchema());
            assertEquals(2, users.count());
            List<Document> top = users.find(Query.where("score", Operator.GTE, 95));
            assertEquals(1, top.size());
            assertEquals("Vikram", top.get(0).getString("name"));
        }
    }

    @Test
    void testSchemaValidationRejectsInvalidRecord(@TempDir Path tempDir) throws Exception {
        VaultConfig config = VaultConfig.builder(tempDir).build();
        try (VaultDatabase db = VaultDatabase.open(config)) {
            Table users = db.openTable(userSchema());
            assertThrows(SchemaValidationException.class, () ->
                    users.insert(new Document().put("name", "NoSkill").put("score", 50)));
        }
    }

    @Test
    void testConcurrentInsertsAndReads(@TempDir Path tempDir) throws Exception {
        VaultConfig config = VaultConfig.builder(tempDir).build();
        try (VaultDatabase db = VaultDatabase.open(config)) {
            Table users = db.openTable(userSchema());
            ExecutorService pool = Executors.newFixedThreadPool(4);

            for (int i = 0; i < 40; i++) {
                final int idx = i;
                pool.submit(() -> users.insert(new Document()
                        .put("name", "User-" + idx)
                        .put("skill", idx % 2 == 0 ? "Java" : "Python")
                        .put("score", 50 + idx)));
            }
            pool.shutdown();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
            assertEquals(40, users.count());
        }
    }
}
