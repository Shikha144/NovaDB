# NovaDB

### A Java-Based Database Management System

NovaDB is a Java-based database engine built to explore and implement the core architectural components of modern database management systems.

It brings together a custom storage engine, SQL parsing and query execution, indexing structures, transaction management, recovery mechanisms, and Raft-based replication.

Designed around database internals and systems engineering, NovaDB explores how data is stored, indexed, queried, recovered, and coordinated across distributed nodes.

---

## Architecture

NovaDB is organized into interconnected subsystems responsible for data storage, query processing, transaction coordination, and replication.

```mermaid
flowchart TD
    A["SQL Client"] --> B["Netty Communication Layer"]
    B --> C["SQL Parser"]
    C --> D["Query Optimizer"]
    D --> E["Query Execution Engine"]
    E --> F["Storage Engine"]
    F --> G["Buffer Pool"]
    G --> H["Heap Pages & Database Files"]
    F --> I["B+ Tree Index"]
    F --> J["Hash Index"]
    E --> K["Transaction Manager"]
    K --> L["MVCC & Lock Management"]
    K --> M["Undo / Redo Logging"]
    M --> N["Crash Recovery"]
    K --> O["Raft Replication"]
```

## Key Features

### 1. Storage Engine
- Page-oriented storage architecture.
- Heap-based record storage.
- Database file and page management.
- Buffer pool for page caching and management.
- Record identifiers and table descriptors.
- Typed fields for integer, double, and string values.

### 2. Indexing
NovaDB implements two indexing approaches:

**B+ Tree Index**
- Internal and leaf page structures.
- Tree-based key organization.
- Page management and traversal.
- Index-based sequential scans.

**Hash Index**
- Hash-based record lookup.
- Hash page management.
- Index entry and page-holder structures.

### 3. SQL Processing and Query Execution
The SQL processing subsystem includes parsing and execution components for:

- CREATE TABLE
- SELECT
- INSERT
- UPDATE
- DELETE

The query execution engine includes:
- Sequential scans.
- Filtering and projection.
- Aggregation.
- Sorting and ordering.
- Hash-based joins.
- General join execution.
- Union operations.

### 4. Query Optimization
NovaDB includes query optimization components designed to support efficient query planning.

- Logical query plans.
- Join optimization.
- Table statistics.
- Integer, double, and string histograms.
- Cost-based query planning components.

### 5. Transaction Management
The transaction subsystem includes:

- Transaction lifecycle management.
- Transaction identifiers.
- Multi-Version Concurrency Control (MVCC).
- Read views and snapshot management.
- Record-level locking.
- Lock table management.
- Deadlock-related exception handling.
- Commit and rollback operations.

### 6. Logging and Recovery
NovaDB includes an undo/redo logging subsystem for transaction recovery.

Components include:
- Undo logging.
- Redo logging.
- Insert, update, and delete redo records.
- Log buffering.
- Checkpoint management.
- Recovery processing.
- Log purging.

### 7. Distributed Replication
NovaDB includes a Raft-based replication subsystem with components for:

- Leader, follower, and candidate states.
- Leader election.
- Vote requests and responses.
- AppendEntries requests and responses.
- Replication log management.
- Commit coordination.
- RPC-based node communication.

### 8. Client-Server Communication
The networking layer uses Netty to support client-server communication.

Features include:
- TCP-based communication.
- Client and server bootstrapping.
- Message encoding and decoding.
- SQL message handling.
- Interactive SQL shell.
- SQL script execution through the `source` command.

---

## Technology Stack

| Technology | Version / Purpose |
|---|---|
| Java | 17 |
| Apache Maven | Build and dependency management |
| Netty | 4.1.68.Final |
| Lombok | 1.18.24 |
| JUnit | 4.13.1 |
| JSQLParser | SQL parsing API used in source |

---

## Project Structure

```text
NovaDB/
├── src/
│   ├── main/
│   │   └── java/
│   │       └── novadb/
│   │           ├── common/
│   │           ├── exception/
│   │           ├── execution/
│   │           ├── index/
│   │           │   ├── btree/
│   │           │   └── hash/
│   │           ├── log/
│   │           ├── optimizer/
│   │           ├── parser/
│   │           ├── replication/
│   │           ├── storage/
│   │           ├── transaction/
│   │           ├── transport/
│   │           ├── Client1.java
│   │           ├── Server.java
│   │           └── ...
│   └── test/
│       └── java/
│           └── happydb/
│               ├── common/
│               ├── execution/
│               ├── index/
│               ├── log/
│               ├── optimizer/
│               ├── parser/
│               ├── replication/
│               ├── storage/
│               └── transaction/
├── pom.xml
└── README.md
```

---

## Getting Started

### Prerequisites

Make sure the following are installed:

- JDK 17 or later
- Apache Maven 3.x
- Git

### 1. Clone the Repository

```bash
git clone https://github.com/Shikha144/NovaDB.git
cd NovaDB
```

### 2. Build the Project

```bash
mvn clean package
```

### 3. Run Tests

```bash
mvn test
```

### 4. Start the Database Server

Run the `novadb.Server` main class from your IDE.

The server initializes the database and starts listening on:

```text
127.0.0.1:2048
```

### 5. Start the Database Client

Run the `novadb.Client1` main class.

The client connects to the database server and launches the interactive SQL shell.

SQL commands are submitted using semicolons (`;`).

The shell also supports:

```text
exit
quit
source <file-path>
```

The `source` command executes SQL statements from a script file.

---

## Testing

NovaDB includes JUnit-based tests across several subsystems:

| Module | Test Coverage |
|---|---|
| Common | Database utilities, catalog, files |
| Storage | Pages, fields, records, locking |
| Indexing | B+ Tree and Hash indexes |
| Execution | Aggregation, scans, joins, filtering |
| Parser | CREATE, INSERT, SELECT, UPDATE, DELETE |
| Optimizer | Histograms and join optimization |
| Transactions | Lock management and MVCC |
| Logging | Undo/redo logs and recovery |
| Replication | Raft log management |

Run the test suite using:

```bash
mvn test
```

---

## Design Goals

NovaDB is developed around the following engineering principles:

- **Modularity:** Separate database responsibilities into independent subsystems.
- **Data Integrity:** Explore transactional consistency and recovery mechanisms.
- **Efficient Data Access:** Implement indexing and buffer management.
- **Query Processing:** Build structured query execution and optimization components.
- **Concurrency:** Explore MVCC and lock-based transaction coordination.
- **Distributed Systems:** Implement Raft-based replication components.

---

## Future Improvements

Potential areas for continued development:

- [ ] Expand SQL language and query support.
- [ ] Improve query optimization strategies.
- [ ] Enhance buffer pool and storage performance.
- [ ] Expand transaction isolation testing.
- [ ] Strengthen crash recovery validation.
- [ ] Test Raft behavior under node failures and network partitions.
- [ ] Add performance benchmarks.
- [ ] Improve distributed deployment and configuration.
- [ ] Expand integration and stress testing.

---

## Contributing

Contributions, suggestions, and technical discussions are welcome.

1. Fork the repository.
2. Create a feature branch.
3. Implement your changes.
4. Add relevant tests.
5. Submit a pull request with a description of your changes.

---

## License

No license information has been provided in the current project files. Please add a LICENSE file to specify the terms under which NovaDB can be used and distributed.

---

## Author

**Shikha Sharma**

GitHub: [@Shikha144](https://github.com/Shikha144)

Project: [NovaDB](https://github.com/Shikha144/NovaDB)

---

<p align="center">
  <b>NovaDB</b>
  <br/>
  <i>Exploring the internals of database systems.</i>
</p>
