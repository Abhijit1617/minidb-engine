package com.example.minidb.demo;

import com.github.sepgh.testudo.context.DatabaseContextConfigurator;
import com.github.sepgh.testudo.context.EngineConfig;
import com.github.sepgh.testudo.exception.DeserializationException;
import com.github.sepgh.testudo.exception.InternalOperationException;
import com.github.sepgh.testudo.exception.SerializationException;
import com.github.sepgh.testudo.operation.CollectionOperation;
import com.github.sepgh.testudo.operation.CollectionSelectOperation;
import com.github.sepgh.testudo.operation.query.Operation;
import com.github.sepgh.testudo.operation.query.Query;
import com.github.sepgh.testudo.scheme.ModelToCollectionConverter;
import com.github.sepgh.testudo.scheme.Scheme;
import com.github.sepgh.testudo.scheme.annotation.Collection;
import com.github.sepgh.testudo.scheme.annotation.Field;
import com.github.sepgh.testudo.scheme.annotation.Index;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class MiniDbDemo {

    private MiniDbDemo() {}

    public static void main(String[] args)
            throws SerializationException, InternalOperationException, DeserializationException {

        Path dataDirectory = Path.of("data");
        try {
            Files.createDirectories(dataDirectory);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to create data directory", e);
        }

        DemoDatabase database = new DemoDatabase(dataDirectory.toString());
        var context = database.databaseContext();

        try {
            CollectionOperation users = context.getOperation("users");

            users.insert().execute(new User(null, "Aarav", "Java"));
            users.insert().execute(new User(null, "Meera", "SQL"));
            users.insert().execute(new User(null, "Kabir", "Java"));

            CollectionSelectOperation<?> select = users.select();

            System.out.println("=== MiniDB Demo ===");
            System.out.println("Total users: " + select.count());

            System.out.println("\nUsers with Java skill:");
            List<User> javaUsers = select
                    .query(new Query("skill", Operation.EQ, "Java"))
                    .asList(User.class);

            javaUsers.forEach(user ->
                    System.out.printf("%d | %s | %s%n",
                            user.getId(), user.getName(), user.getSkill()));

            System.out.println("\nDatabase is working.");
            System.out.println("Data directory: " + dataDirectory.toAbsolutePath());

        } finally {
            context.shutdownGracefully();
        }
    }

    private static final class DemoDatabase extends DatabaseContextConfigurator {

        private final String path;

        private DemoDatabase(String path) {
            this.path = path;
        }

        @Override
        public EngineConfig engineConfig() {
            return EngineConfig.builder()
                    .baseDBPath(path)
                    .clusterKeyType(EngineConfig.ClusterKeyType.LONG)
                    .build();
        }

        @Override
        public Scheme scheme() {
            Scheme scheme = Scheme.builder()
                    .dbName("minidb-demo")
                    .version(1)
                    .build();

            scheme.getCollections().add(
                    new ModelToCollectionConverter(User.class).toCollection()
            );

            return scheme;
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Collection(id = 1, name = "users")
    public static class User {

        @Field(id = 1)
        @Index(primary = true, autoIncrement = true)
        private Integer id;

        @Field(id = 2, maxLength = 40)
        private String name;

        @Field(id = 3, maxLength = 30)
        @Index
        private String skill;
    }
}
