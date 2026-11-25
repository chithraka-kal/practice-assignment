# Credit Account API

A Spring Boot 3 application that manages credit accounts, customer credit limits, invoices, and payments on a relational database. It demonstrates production-grade relational modeling, optimistic concurrency controls, SQL query optimization backed by PostgreSQL execution plans, and comprehensive solutions for the JPA/Hibernate N+1 query problem.

---

## Getting Started

### Prerequisites
- Java 17 or higher
- Apache Maven 3.8+
- Docker and Docker Compose (for PostgreSQL query plan exercises)

### Build and Run

1. **Run automated tests (uses H2 in PostgreSQL mode):**
   ```bash
   mvn test
   ```

2. **Run the application locally (H2 default):**
   ```bash
   mvn spring-boot:run
   ```

3. **Start PostgreSQL via Docker Compose:**
   ```bash
   docker compose up -d
   ```
   *(Container maps to port `5433` by default to prevent conflicts with any pre-existing local PostgreSQL service).*

---

## Domain Model & Schema

```mermaid
erDiagram
    CUSTOMER ||--o{ CREDIT_ACCOUNT : owns
    CREDIT_ACCOUNT ||--o{ INVOICE : contains
    INVOICE ||--o{ PAYMENT : settles

    CUSTOMER {
        bigint id PK
        varchar name
        varchar email UK
        timestamp created_at
    }

    CREDIT_ACCOUNT {
        bigint id PK
        bigint customer_id FK
        varchar account_number UK
        numeric credit_limit
        numeric outstanding_balance
        varchar status
        bigint version
    }

    INVOICE {
        bigint id PK
        bigint account_id FK
        varchar invoice_number UK
        numeric amount
        numeric outstanding_amount
        date issue_date
        date due_date
        varchar status
        bigint version
    }

    PAYMENT {
        bigint id PK
        bigint invoice_id FK
        numeric amount
        timestamp paid_at
        varchar reference
    }
```

### Relational Constraints
- **Primary & Foreign Keys:** All primary keys use `BIGINT GENERATED ALWAYS AS IDENTITY`. Foreign keys enforce relational integrity (`ON DELETE RESTRICT` semantics).
- **Unique Constraints:** `customer.email`, `credit_account.account_number`, and `invoice.invoice_number` are strictly unique.
- **Check Constraints (Defense in Depth):**
  - Account: `credit_limit >= 0`, `outstanding_balance >= 0`, `outstanding_balance <= credit_limit`.
  - Invoice: `amount > 0`, `outstanding_amount >= 0`, `outstanding_amount <= amount`.
  - Payment: `amount > 0`.

---

## Design Decisions

- **`BigDecimal` & `NUMERIC(19,2)`:** Prevents IEEE 754 binary floating-point representation anomalies in monetary arithmetic.
- **Flyway & `ddl-auto=validate`:** Flyway has exclusive ownership of schema changes across environments. Hibernate only verifies schema compliance at application startup, preventing runtime DDL mutations.
- **Explicit `FetchType.LAZY` on all associations:** `@ManyToOne` defaults to eager loading in JPA, which silently triggers N+1 sub-queries whenever parent entities are queried. Setting all relationships to `LAZY` prevents unintended joins or secondary queries.
- **`open-in-view=false`:** Disables keeping the persistence context open throughout web request rendering. This forces lazy loading to happen strictly within transactional service boundaries.
- **Optimistic Locking via `@Version`:** Both `CreditAccount` and `Invoice` maintain version numbers. Concurrent updates to the same account collide on version check and throw optimistic locking exceptions mapped to HTTP 409 Conflict.
  - *Comparison with Pessimistic Locking:* Pessimistic locking (`SELECT ... FOR UPDATE`) would hold row locks during transaction execution, avoiding 409 errors but introducing connection pool contention, reduced throughput, and potential deadlocks under high concurrency.
- **Default Isolation Level (READ COMMITTED):** Prevents reading uncommitted (dirty) rows. Non-repeatable reads and phantom reads remain possible within the isolation level, but optimistic versioning guards against lost updates.
- **`IDENTITY` Primary Keys:** Simple and natively supported across PostgreSQL and modern databases. The trade-off is that Hibernate cannot batch `INSERT` operations (since it must immediately retrieve the generated identity); this trade-off was accepted because invoice issuance and payments are transactional discrete operations rather than bulk ingest pipelines.
- **Denormalized `outstanding_balance` on `CreditAccount`:** Storing `outstanding_balance` directly on the account avoids running an expensive `SUM()` across all account invoices for every limit check. To guard against balance drift, the service updates both invoice and account in the same transaction, and automated integration tests verify that `account.outstandingBalance` remains equal to `SUM(invoice.outstandingAmount)`.

---

## The N+1 Problem: Measurement and Strategies

When rendering `GET /accounts/overview` across 20 accounts (with 5 invoices each), retrieving invoice counts and totals requires accessing child collections.

| Strategy | Query Pattern | Statements | Pros | Cons |
|---|---|:---:|---|---|
| `naive` | `findAll()` + touch `getInvoices()` | **21** | Simple code | Issues N queries; catastrophic at scale |
| `fetch-join` | JPQL `JOIN FETCH a.invoices` | **1** | Single query, loads full entities | Cannot paginate collections directly in SQL |
| `entity-graph` | `@EntityGraph(attributePaths = "invoices")` | **1** | Declarative mapping on repository | Same collection pagination limitations |
| `batch` | Lazy load with `@BatchSize(size = 10)` | **3** | Universal safety net; simple | Still issues multiple queries (1 + ceil(N/size)) |
| `projection` | Direct DTO selection with `GROUP BY` | **1** | Fastest; no entity instantiation overhead | Read-only; cannot mutate entities |

### Naive SQL Statement Trace Snippet
```sql
-- 1 query for accounts
select ca1_0.id, ca1_0.account_number, ca1_0.credit_limit, ca1_0.outstanding_balance from credit_account ca1_0;

-- 20 repeated individual queries for each account's invoice collection
select i1_0.account_id, i1_0.id, i1_0.amount from invoice i1_0 where i1_0.account_id = ?;
select i1_0.account_id, i1_0.id, i1_0.amount from invoice i1_0 where i1_0.account_id = ?;
-- ... [repeated 18 more times] ...
```

### Recommendation
For read-only overview endpoints, use **Projections** because they fetch only required aggregates without entity lifecycle overhead. For workflows requiring entity modifications, use **Fetch Joins** or **Entity Graphs**, and keep `@BatchSize` configured as an application-wide safety net.

---

## SQL Optimization & Execution Plans

All execution plans were measured on PostgreSQL 16 with a realistic volume of 200,000 invoices and 2,000 accounts.

### Exercise 1: Filtered and Sorted Listing (Before vs After Index)
*Query:* `SELECT * FROM invoice WHERE account_id = 1 ORDER BY due_date, id LIMIT 20;`

| State | Execution Plan Type | Shared Buffers | Execution Time | Evidence File |
|---|---|:---:|:---:|---|
| **Before (V1)** | Parallel Seq Scan + Top-N Heapsort | 2,515 hits | **10.10 ms** | [explain-1-before.txt](file:///run/media/chithraka/829a8d81-081f-42c2-90e0-67ef311faccc/Practice%20Assingment/project%202/docs/explain-1-before.txt) |
| **After (V2)** | Index Scan via `idx_invoice_account_due` | 7 (4 hit, 3 read) | **0.08 ms** | [explain-1-after.txt](file:///run/media/chithraka/829a8d81-081f-42c2-90e0-67ef311faccc/Practice%20Assingment/project%202/docs/explain-1-after.txt) |

- **Why column order `(account_id, due_date, id)` matters:** PostgreSQL can navigate directly to the `account_id` subtree in the B-Tree, and because the index leaf nodes are already sorted by `due_date, id`, PostgreSQL reads the top 20 tuples immediately without a sort step. If the order were `(due_date, account_id, id)`, the database could not filter on `account_id` without scanning index entries across all due dates.

### Exercise 2: Deep Offset vs Keyset Pagination
*Query on Account 1 (10,000 invoices):*

| Method | Query / Predicate | Rows Scanned | Buffers | Execution Time | Evidence File |
|---|---|:---:|:---:|:---:|---|
| **Offset** | `OFFSET 5000 LIMIT 20` | 5,020 rows | 92 buffers | **1.05 ms** | [explain-2-offset.txt](file:///run/media/chithraka/829a8d81-081f-42c2-90e0-67ef311faccc/Practice%20Assingment/project%202/docs/explain-2-offset.txt) |
| **Keyset** | `WHERE ... (due_date, id) > (:d, :id) LIMIT 20` | 20 rows | 92 buffers | **1.34 ms** | [explain-2-keyset.txt](file:///run/media/chithraka/829a8d81-081f-42c2-90e0-67ef311faccc/Practice%20Assingment/project%202/docs/explain-2-keyset.txt) |

- **Comparison:** Offset pagination requires reading and discarding 5,000 index tuples before extracting the 20 requested rows. Keyset pagination provides constant performance at arbitrary depths and avoids duplicate or skipped rows if data shifts between user requests.

---

## Known Limitations

1. **Authentication & Authorization:** Endpoints currently lack security filters or RBAC controls.
2. **Payment Idempotency:** Payments rely on unique caller references, but do not yet enforce dedicated idempotency keys at the API header level.
3. **No Automatic Retry on 409:** Callers receive 409 Conflict on optimistic concurrency collisions and must handle client-side retries.
4. **Synthetic Test Data:** Performance measurements reflect synthetic generated records.
