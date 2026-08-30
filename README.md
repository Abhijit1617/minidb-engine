# MiniDB Engine

A small embedded database engine written in Java.

This repository is organized as a learning-focused database project. The engine demonstrates how common database building blocks fit together: page-oriented storage, indexes, serialization, caching, locking, and query operations.

## What this project demonstrates

- Java 21
- Maven
- Disk-based page storage
- B+Tree indexes
- Bitmap and list-based indexes
- LRU-style caching components
- Model serialization and deserialization
- Collection-level reader/writer locking
- Insert, select, update, and delete operations
- Basic query operators such as `EQ`, `LT`, `LTE`, `GT`, and `GTE`
- Schema/version management
- Graceful shutdown

## Quick start

### Requirements

- JDK 21+
- Maven 3.9+

Check:

```powershell
java -version
mvn -version
```

### Run the demo

From the project root:

```powershell
mvn clean compile
mvn exec:java
```

The demo creates a local `data` directory, inserts sample records, performs a query, prints the results, and shuts the database down cleanly.

Expected output is similar to:

```text
=== MiniDB Demo ===
Total users: 3

Users with Java skill:
1 | Aarav | Java
3 | Kabir | Java

Database is working.
```

The numeric IDs may differ if an existing `data` directory is reused.

## Run tests

```powershell
mvn clean test
```

The test suite exercises storage, indexing, serialization, query, and collection operations.

> On Windows, some storage/schema tests can be sensitive to file handles and timing. If a test fails with a `FileSystemException` mentioning `scheme.json`, run the test command again after the previous Maven process has fully exited.

## Project structure

```text
src/main/java/
├── com/github/sepgh/testudo/
│   ├── context/       # Engine configuration and database context
│   ├── ds/            # Low-level data structures
│   ├── index/         # Index implementations
│   ├── operation/     # CRUD and query operations
│   ├── scheme/        # Collection/schema definitions
│   ├── serialization/ # Model serialization
│   ├── storage/       # Disk and index storage
│   └── utils/         # Shared utilities
│
└── com/example/minidb/
    └── demo/          # Application-level demo
```

## Example use case

The included demo models a small `users` collection with:

- an auto-increment primary key
- a name field
- an indexed skill field

The example inserts records and queries the index to find users with a selected skill.

## Learning goals

The main goal is to understand database internals rather than compete with production databases. The codebase is intentionally focused on the mechanics behind storage and indexing.

## Project status

This is an educational project. It is not intended to replace SQLite, PostgreSQL, MySQL, or another production database.

## Attribution and learning note

The engine codebase was studied from an existing educational database implementation and then used as a base for learning and experimentation. New application-level code, the demo, project configuration, and documentation in this repository are maintained as part of this learning project.

When publishing or submitting the project, keep the original attribution/license information required by the source repository.
