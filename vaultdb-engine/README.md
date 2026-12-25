# VaultDB Engine

A lightweight, persistent embedded database engine written in pure Java (zero external runtime dependencies).

VaultDB implements core relational/document database internals from scratch: slotted disk pages, an LRU buffer pool, Write-Ahead Logging (WAL) with CRC32 crash recovery, B+Tree primary indexing, secondary indexes, schema validation, reader-writer concurrency control, and an index-aware query engine.

## Architecture

```text
+---------------------------------------------------------------+
|                      VaultDatabase API                        |
|          (Catalog, Tables, Transactions, Checkpoints)         |
+-------------------------------+-------------------------------+
                                |
        +-----------------------+-----------------------+
        v                                               v
+-----------------------+                       +-----------------------+
|     QueryExecutor     |                       |    Schema Validator   |
| (Index Scan / Filter) |                       |  (Types & Required)   |
+-----------+-----------+                       +-----------+-----------+
            |                                               |
            v                                               v
+-----------------------+                       +-----------------------+
|   Indexing Layer      |                       |  Concurrency Control  |
| - B+Tree Primary Idx  |                       | ReentrantReadWriteLock|
| - Secondary Indexes   |                       +-----------+-----------+
+-----------+-----------+                                   |
            |                                               |
            +-----------------------+-----------------------+
                                    v
+---------------------------------------------------------------+
|                       Storage Engine                          |
|  BufferPoolManager (LRU) -> DiskManager (4KB Slotted Pages)   |
|  WriteAheadLog (WAL + CRC32 Checksums for Crash Recovery)     |
+---------------------------------------------------------------+
```

## Key Features

- **Slotted Disk Pages (`Page`, `DiskManager`)**: Fixed 4KB binary pages with header metadata, slot directory, and variable-length record storage.
- **LRU Buffer Pool (`BufferPoolManager`)**: In-memory page cache with automatic dirty-page write-back on eviction and flush.
- **Write-Ahead Logging (`WriteAheadLog`)**: Append-only binary log with CRC32 checksums for durability and automatic recovery on restart.
- **B+Tree Primary Index (`BPlusTree`)**: Generic, order-configurable B+Tree with linked leaf nodes for fast point lookups (`O(log n)`) and ordered range scans.
- **Secondary Indexes (`SecondaryIndex`)**: Supports duplicate values and fast `EQ`, `GT`, `GTE`, `LT`, `LTE` index scans.
- **Query Engine (`Query`, `QueryExecutor`)**: Fluent query builder with automatic index selection, multi-condition filtering (`AND`), sorting, and `limit`/`offset`.
- **Thread Safety**: Table-level `ReentrantReadWriteLock` allowing concurrent readers and safe serialized writes.
- **Zero Runtime Dependencies**: Built purely on the Java Standard Library (JDK 17+).

## Quick Start

### Prerequisites
- JDK 17 or JDK 21+
- Maven 3.9+

### Compile & Run Demo
```bash
mvn clean compile
mvn exec:java
```
On Windows PowerShell, you can also run:
```powershell
.\run.ps1
```

### Run Unit & Integration Tests
```bash
mvn clean test
```

## Project Structure

```text
src/
├── main/java/com/vaultdb/
│   ├── config/        # VaultConfig (builder-based engine settings)
│   ├── demo/          # VaultDbDemo (end-to-end sample application)
│   ├── engine/        # VaultDatabase, Table, custom exceptions
│   ├── index/         # BPlusTree, SecondaryIndex
│   ├── model/         # Document, RecordId, Schema, FieldType
│   ├── query/         # Query, Operator, QueryExecutor
│   └── storage/       # Page, DiskManager, BufferPoolManager, WriteAheadLog
└── test/java/com/vaultdb/
    ├── BPlusTreeTest.java
    ├── BufferPoolAndPageTest.java
    └── VaultDatabaseTest.java
```
