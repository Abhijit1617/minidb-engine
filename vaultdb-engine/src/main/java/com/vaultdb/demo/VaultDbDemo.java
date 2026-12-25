package com.vaultdb.demo;

import com.vaultdb.config.VaultConfig;
import com.vaultdb.engine.Table;
import com.vaultdb.engine.VaultDatabase;
import com.vaultdb.model.Document;
import com.vaultdb.model.FieldType;
import com.vaultdb.model.Schema;
import com.vaultdb.query.Operator;
import com.vaultdb.query.Query;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public final class VaultDbDemo {

    private VaultDbDemo() {}

    public static void main(String[] args) throws IOException {
        Path dataDir = Path.of("vault-data");

        VaultConfig config = VaultConfig.builder(dataDir)
                .pageSize(4096)
                .bufferPoolSize(32)
                .bTreeOrder(16)
                .walEnabled(true)
                .build();

        Schema developersSchema = Schema.builder("developers")
                .field("name", FieldType.STRING, true, false)
                .indexedField("skill", FieldType.STRING, true)
                .indexedField("experience", FieldType.INT, true)
                .field("city", FieldType.STRING, false, false)
                .build();

        System.out.println("=== VaultDB Engine Demo ===");

        try (VaultDatabase db = VaultDatabase.open(config)) {
            Table developers = db.openTable(developersSchema);

            if (developers.count() == 0) {
                developers.insert(new Document()
                        .put("name", "Aarav Sharma")
                        .put("skill", "Java")
                        .put("experience", 3)
                        .put("city", "Pune"));

                developers.insert(new Document()
                        .put("name", "Meera Nair")
                        .put("skill", "Python")
                        .put("experience", 2)
                        .put("city", "Bengaluru"));

                developers.insert(new Document()
                        .put("name", "Kabir Verma")
                        .put("skill", "Java")
                        .put("experience", 5)
                        .put("city", "Hyderabad"));

                developers.insert(new Document()
                        .put("name", "Ananya Deshmukh")
                        .put("skill", "SQL")
                        .put("experience", 1)
                        .put("city", "Nagpur"));
            }

            System.out.println("Total records: " + developers.count());

            System.out.println("\n1. Indexed lookup (skill = Java, sorted by experience desc):");
            List<Document> javaDevs = developers.find(
                    Query.where("skill", Operator.EQ, "Java")
                            .sortBy("experience", false)
            );
            printDocs(javaDevs);

            System.out.println("\n2. Range query (experience >= 2, sorted by name asc):");
            List<Document> experienced = developers.find(
                    Query.where("experience", Operator.GTE, 2)
                            .sortBy("name", true)
            );
            printDocs(experienced);

            System.out.printf("%nBuffer Pool Stats -> Hits: %d, Misses: %d%n",
                    developers.getCacheHits(), developers.getCacheMisses());
        }

        System.out.println("\nDatabase checkpointed and closed cleanly.");
    }

    private static void printDocs(List<Document> docs) {
        for (Document doc : docs) {
            System.out.printf("  ID=%d | %-16s | %-6s | %d yrs | %s%n",
                    doc.getId(),
                    doc.getString("name"),
                    doc.getString("skill"),
                    doc.getInt("experience"),
                    doc.getString("city"));
        }
    }
}
