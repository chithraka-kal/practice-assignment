# Project B: Credit Account API

Build guide for the developer (or coding agent) implementing this project.

## 1. Purpose

Build a small Spring Boot application that manages credit accounts, invoices and payments on a relational database. The point of the exercise is to show four things in working code, each with evidence:

1. Sensible relational modeling (tables, keys, constraints, indexes).
2. Transactions and concurrency handled on purpose, not by accident.
3. SQL optimization backed by query plans, with a before and an after.
4. The N+1 query problem in JPA/Hibernate, reproduced deliberately, measured, and fixed in more than one way.

The person submitting this must be able to explain every decision. Favour small, readable code. Every claim in the README ("this is faster", "this removes N+1") needs a number or a query plan next to it.

## 2. Constraints

- Java 17 or later, Spring Boot 3.x (3.3 or later), Maven, single module.
- Spring Web, Spring Data JPA, Bean Validation, Flyway.
- H2 in PostgreSQL mode for the default run and for automated tests.
- PostgreSQL (through `docker-compose.yml`) for the query plan exercises. Query plans from H2 are not representative, so the plan evidence must come from PostgreSQL.
- JUnit 5 and Spring Boot Test. No other test libraries.
- All money is `BigDecimal` with `NUMERIC(19,2)` columns. Never `double`.
- Set `spring.jpa.open-in-view=false`. Lazy loading in the controller layer would hide the N+1 problem you are trying to show.
- Set `spring.jpa.hibernate.ddl-auto=validate`. Flyway owns the schema, Hibernate only checks it.
- Base package: `com.example.creditaccount`.

## 3. Domain

A customer has one or more credit accounts. An account has a credit limit. Invoices are issued against an account and use up part of that limit. Payments reduce an invoice's outstanding amount and free up the limit again.

```
Customer 1 --- * CreditAccount 1 --- * Invoice 1 --- * Payment
```

### Tables

All primary keys are `BIGINT GENERATED ALWAYS AS IDENTITY`. Mention in the README that `IDENTITY` prevents Hibernate from batching inserts, and why you accepted that for this project.

`customer`
- `id`, `name` (not null), `email` (not null, unique), `created_at` (not null)

`credit_account`
- `id`, `customer_id` (FK, not null), `account_number` (not null, unique)
- `credit_limit` NUMERIC(19,2) not null
- `outstanding_balance` NUMERIC(19,2) not null, the sum of the outstanding amounts of the account's invoices, kept up to date inside the same transaction that changes an invoice
- `status` (`ACTIVE`, `SUSPENDED`)
- `version` BIGINT not null, for optimistic locking
- Check constraints: `credit_limit >= 0`, `outstanding_balance >= 0`, `outstanding_balance <= credit_limit`

`invoice`
- `id`, `account_id` (FK, not null), `invoice_number` (not null, unique)
- `amount` NUMERIC(19,2) not null, `outstanding_amount` NUMERIC(19,2) not null
- `issue_date`, `due_date` (both not null)
- `status` (`OPEN`, `PARTIALLY_PAID`, `PAID`)
- `version` BIGINT not null
- Check constraints: `amount > 0`, `outstanding_amount >= 0`, `outstanding_amount <= amount`

`payment`
- `id`, `invoice_id` (FK, not null), `amount` NUMERIC(19,2) not null (`> 0`), `paid_at` not null, `reference` (not null)

The database constraints are the last line of defence. The service layer checks the same rules first so callers get a clear error, but the constraints must still be there.

### Entities

- One JPA entity per table, in package `domain`.
- Every `@ManyToOne` and every `@OneToMany` must be declared `LAZY`. `@ManyToOne` is eager by default in JPA, which silently creates a second kind of N+1. Call this out in the README.
- `CreditAccount.invoices` is a `@OneToMany(mappedBy = "account")` collection. `Invoice.payments` likewise.
- Add helper methods that keep both sides of a relationship in sync (`account.addInvoice(invoice)`), and do not expose the mutable collections directly.
- Use `@Version` on `CreditAccount` and `Invoice`.
- Do not use Lombok `@Data` on entities. If Lombok is used at all, restrict it to getters, and write `equals` and `hashCode` by hand (or leave them at the default identity behaviour and say why).

## 4. Migrations (Flyway)

Keep migrations in `src/main/resources/db/migration`.

- `V1__create_schema.sql`: tables, keys, unique constraints, check constraints. Include only the indexes the database creates for you (primary keys, unique constraints). Do not add the performance indexes yet.
- `V2__add_indexes.sql`: the performance indexes from section 8.

Keeping the indexes in a separate migration is deliberate. It lets you capture a "before" query plan on V1 and an "after" plan on V2 against the same data.

## 5. REST API

Use DTOs (records) for requests and responses. Never return entities from controllers. Validate input with Bean Validation and return `400` with a `ProblemDetail` body when validation fails.

| Method and path | What it does |
|---|---|
| `POST /customers` | Create a customer |
| `GET /customers/{id}` | Get a customer |
| `POST /customers/{id}/accounts` | Open a credit account with a limit |
| `GET /accounts/{id}` | Account details: limit, outstanding balance, available credit |
| `GET /accounts` | Paged list of accounts (`page`, `size`) |
| `POST /accounts/{id}/invoices` | Issue an invoice, subject to the credit limit |
| `GET /accounts/{id}/invoices` | Invoices of one account, offset pagination (`page`, `size`), ordered by due date then id |
| `GET /accounts/{id}/invoices/keyset` | Same data, keyset pagination (`afterDueDate`, `afterId`, `size`) |
| `POST /invoices/{id}/payments` | Apply a payment to an invoice |
| `GET /accounts/overview?strategy=...` | The N+1 demonstration endpoint, see section 7 |

Error mapping (one `@RestControllerAdvice`, `ProblemDetail` bodies):

| Situation | Status |
|---|---|
| Entity not found | 404 |
| Bean Validation failure | 400 |
| Business rule broken (limit exceeded, overpayment, account suspended) | 422 |
| Optimistic locking failure (someone else changed the row first) | 409 |

## 6. Transactions and concurrency

### Rules for the service layer

- Put `@Transactional` on service methods, never on controllers or repositories.
- Read-only methods use `@Transactional(readOnly = true)`.
- DTO mapping happens inside the service, inside the transaction, so lazy associations can still be loaded when you intend them to be.
- The default isolation level (READ COMMITTED on PostgreSQL) is used. State this in the README and explain what it does and does not protect against.
- Spring rolls back on unchecked exceptions by default and does not roll back on checked ones. Business exceptions in this project extend `RuntimeException`. Mention why.
- Do not call a `@Transactional` method from another method of the same class and expect the annotation to apply (self-invocation bypasses the proxy). Structure the code so this never comes up, and mention it in the README.

### Issue an invoice

Inside one transaction:

1. Load the account. Reject if it is not `ACTIVE`.
2. Check `outstandingBalance + amount <= creditLimit`. Reject with a business exception if not.
3. Create the invoice with `outstandingAmount = amount` and status `OPEN`.
4. Increase the account's `outstandingBalance` by the amount.
5. Save both.

### Apply a payment

Inside one transaction:

1. Load the invoice (and its account).
2. Reject if the amount is zero or negative, or larger than the invoice's outstanding amount.
3. Create the `Payment` record.
4. Reduce the invoice's `outstandingAmount`. Set the status to `PARTIALLY_PAID`, or `PAID` when it reaches zero.
5. Reduce the account's `outstandingBalance` by the same amount.
6. Call a `PaymentAuditLog` component (a simple interface with a logging implementation). This step exists so the rollback test in section 10 has something to make fail after the data has been written.

All six steps succeed together or none of them do.

### Concurrency

Use optimistic locking. Both `CreditAccount` and `Invoice` have a `@Version` field. Because every invoice and every payment changes `outstanding_balance`, concurrent operations on the same account collide on the account's version, which is exactly the protection the credit limit check needs.

When a collision happens, Hibernate throws an optimistic locking exception. Map it to `409` and tell the caller to retry. Do not retry silently inside the service unless you can explain why it is safe.

The README must include a short comparison with pessimistic locking (`SELECT ... FOR UPDATE`): what it would change in this project, what it costs, and when it would be the better choice. You are not required to implement it.

## 7. The N+1 problem

### The scenario

`GET /accounts/overview` returns, for every account: `accountId`, `accountNumber`, `creditLimit`, `outstandingBalance`, `invoiceCount`, `totalInvoiced`. The last two need the account's invoices.

Implement a `strategy` request parameter that chooses how the data is loaded. All strategies must return identical JSON for the same data. That is how you prove the fix did not change behaviour.

| Strategy | How it loads data | Role |
|---|---|---|
| `naive` | `accountRepository.findAll()`, then touch `account.getInvoices()` for each one | The problem ("before") |
| `fetch-join` | A JPQL query with `JOIN FETCH a.invoices` | Fix 1 |
| `entity-graph` | A repository method annotated with `@EntityGraph(attributePaths = "invoices")` | Fix 2 |
| `batch` | Same as `naive`, with `@BatchSize(size = 10)` on the `invoices` collection | Fix 3 |
| `projection` | A single query with `GROUP BY` that returns the overview DTO directly, no entities | Fix 4 |

The `naive` strategy must stay in the code, clearly labelled as the deliberate bad example. Do not "fix" it.

### Expected statement counts

With seed data of 20 accounts, each with 5 invoices, and a persistence context that is empty when the request starts:

| Strategy | SQL statements |
|---|---|
| `naive` | 21 (1 for accounts, 20 for the invoice collections) |
| `fetch-join` | 1 |
| `entity-graph` | 1 |
| `batch` (size 10) | 3 (1 for accounts, then 2 batches of 10 accounts) |
| `projection` | 1 |

These numbers are what the tests assert. If your counts differ, find out why before changing the test. That investigation is part of the learning.

### What to measure with

Enable Hibernate statistics in the test configuration:

```
spring.jpa.properties.hibernate.generate_statistics=true
```

In tests, obtain the statistics from the `SessionFactory`, clear them before the call, run the call, and read `getPrepareStatementCount()`. Also set `logging.level.org.hibernate.SQL=DEBUG` so you can see the statements while developing.

### Pitfalls the README should cover

- **A warm persistence context hides the problem.** If the test seeds data and reads it back in the same transaction or the same `EntityManager`, the entities are already cached and you will see far fewer queries than a real request would produce. Seed in a separate committed transaction, or call `flush()` and `clear()` before measuring.
- **`@DataJpaTest` wraps each test in a transaction.** That is fine for repository tests, but the rollback test in section 10 must run without a surrounding transaction (`@SpringBootTest` with `Propagation.NOT_SUPPORTED`, or no `@Transactional` on the test at all).
- **Collection fetch join plus pagination.** If you add `Pageable` to a fetch-join query on a collection, Hibernate cannot apply `LIMIT` in SQL and logs a warning that it is paginating in memory. Demonstrate the safe pattern: first query a page of account ids (with `LIMIT`), then fetch those accounts with their invoices using `WHERE id IN (:ids)`. Expect 2 or 3 statements depending on whether Spring Data needs a count query. Assert it is no more than 3.
- **Only one collection can be fetch-joined at a time.** Joining both `invoices` and `payments` bags raises `MultipleBagFetchException`. Mention how you would avoid it (separate queries, `Set` instead of `List`, or batch fetching), without necessarily building it.
- **Eager `@ManyToOne` creates its own N+1.** Show, in one short test or README note, what happens to the statement count if `CreditAccount.customer` is left at the default fetch type.

### Which fix to prefer

The README must give a reasoned recommendation, not just list the four options. A reasonable argument: use a projection for read-only endpoints like this overview because it loads only what is needed, use fetch join or entity graph when you need real entities, and use batch fetching as a low-effort safety net across the whole application. Make your own case and back it with the measurements.

## 8. SQL optimization

### Indexes (V2 migration)

PostgreSQL does not create indexes on foreign key columns automatically, so these matter.

```sql
CREATE INDEX idx_invoice_account_due ON invoice (account_id, due_date, id);
CREATE INDEX idx_payment_invoice     ON payment (invoice_id);
CREATE INDEX idx_account_customer    ON credit_account (customer_id);
```

The composite index on `invoice` is shaped to serve the invoice listing queries: filter by `account_id`, sort by `due_date` then `id`. Explain in the README why the column order matters and what would happen if it were `(due_date, account_id, id)`.

### Large data set for plans

Provide `docs/seed.sql` that fills PostgreSQL with realistic volume using `generate_series`, for example 2,000 accounts and 200,000 invoices spread across them, with varied due dates. Run `ANALYZE` after seeding so the planner has statistics. A query plan on 40 rows tells you nothing.

### Query plan evidence

Capture plans with `EXPLAIN (ANALYZE, BUFFERS)` and save the raw output as text files in `docs/`. For each, add two or three plain sentences in the README saying what the plan shows.

1. **Filtered and sorted listing, before and after the index.**
   Query: invoices for one account, `ORDER BY due_date, id`, `LIMIT 20`.
   Before (V1 only): expect a sequential scan with a sort.
   After (V2): expect an index scan with no separate sort step.
   Save as `docs/explain-1-before.txt` and `docs/explain-1-after.txt`.

2. **Deep offset versus keyset.**
   Run the same listing at a deep offset (for example `OFFSET 5000 LIMIT 20` for one account) and with the keyset form (`WHERE (due_date > :d OR (due_date = :d AND id > :id)) ORDER BY due_date, id LIMIT 20`).
   Compare rows scanned, actual time and buffers. Save as `docs/explain-2-offset.txt` and `docs/explain-2-keyset.txt`.

Report the plan type, the actual time and the buffer counts in a small table in the README. If the results are not what you expected, say so and explain what you think happened.

### Pagination

Implement both styles on the invoice listing:

- **Offset** (`page`, `size`): simple, supports jumping to page N, but the database must read and discard every skipped row, so it slows down on deep pages, and rows can shift between requests if data changes.
- **Keyset** (`afterDueDate`, `afterId`, `size`): uses the last row of the previous page as the starting point, stays fast at any depth, but cannot jump to an arbitrary page and needs a stable unique sort key. Here the key is `(due_date, id)`.

Return a `nextCursor` field (the last row's due date and id) in the keyset response. Cap `size` at a sensible maximum (for example 100) and reject larger values.

## 9. Project layout

```
credit-account-api/
  pom.xml
  README.md
  docker-compose.yml          (PostgreSQL for the plan exercises)
  docs/
    seed.sql
    explain-1-before.txt
    explain-1-after.txt
    explain-2-offset.txt
    explain-2-keyset.txt
  src/main/java/com/example/creditaccount/
    CreditAccountApplication.java
    api/         controllers, request/response records, ApiExceptionHandler
    domain/      Customer, CreditAccount, Invoice, Payment, enums, business exceptions
    repository/  Spring Data repositories and custom queries
    service/     CustomerService, AccountService, InvoiceService, PaymentService,
                 OverviewService, PaymentAuditLog
  src/main/resources/
    application.yml
    db/migration/V1__create_schema.sql
    db/migration/V2__add_indexes.sql
  src/test/java/com/example/creditaccount/   (mirrors the main packages)
  src/test/resources/application-test.yml
```

## 10. Tests

Test names read as sentences. Each test checks one behaviour and does not depend on another. Seed test data with a small helper class rather than SQL files, so tests stay readable.

### Service and business rules

- Issuing an invoice within the limit succeeds and raises the account's outstanding balance.
- Issuing an invoice that would exceed the limit is rejected, and nothing is saved.
- Issuing an invoice on a suspended account is rejected.
- Applying a partial payment sets the invoice to `PARTIALLY_PAID` and lowers both outstanding amounts.
- Applying a payment equal to the outstanding amount sets the invoice to `PAID`.
- Overpayment and zero or negative payments are rejected.
- After any sequence of operations, `account.outstandingBalance` equals the sum of its invoices' outstanding amounts.

### Transactions

- **Rollback test.** Replace `PaymentAuditLog` in the test with a version that throws after the payment has been saved. Call the payment service and assert the exception is thrown, no `Payment` row exists, and the invoice and account balances are unchanged. This test must run outside a test-managed transaction, otherwise it proves nothing.
- A test that shows the happy path commits: after a successful payment the data is visible from a fresh `EntityManager`.

### Concurrency

- **Stale update test**, deterministic and without threads. Using `TransactionTemplate`: transaction 1 loads the account; transaction 2 loads the same account, changes it and commits; transaction 1 then changes its stale copy and tries to save. Assert an optimistic locking exception is thrown. Add a controller-level test that this maps to `409`.

### N+1

For each strategy in section 7, with 20 accounts and 5 invoices each:

- The response body is identical to the `naive` response.
- The statement count equals the number in the table in section 7.
- Add a test for the pagination pattern in section 7 that asserts it uses no more than 3 statements.

### Pagination

- Offset pagination returns the right page and total.
- Keyset pagination returns the same rows in the same order as offset pagination, page by page, until the data runs out.
- Keyset pagination handles two invoices with the same due date without skipping or repeating one (this is why `id` is part of the key).
- A `size` above the cap is rejected with `400`.

### API

Use `MockMvc` (or `TestRestTemplate`) for a small number of end-to-end tests: create customer, open account, issue invoice, pay it, read the account. Check the error mapping table in section 5.

### Schema

- One test that starts the application against a clean database and confirms the Flyway migrations apply and Hibernate's `validate` check passes.

## 11. README requirements

Plain, direct language. The README must contain:

1. What the project does, in a few sentences.
2. How to run it (H2 default), how to start PostgreSQL with Docker Compose, how to run the tests.
3. The data model with a diagram (ASCII or Mermaid is fine) and a short note on each constraint.
4. A **Design decisions** section. Cover at least: why `BigDecimal` and `NUMERIC`; why Flyway and `validate`; why everything is `LAZY`; why `open-in-view` is off; why optimistic locking (and what pessimistic would change); why the isolation level is the default; why `IDENTITY` ids; why `outstanding_balance` is stored on the account instead of computed (the trade-off: faster limit check against the risk of drifting out of sync, and how the tests guard against drift).
5. **N+1: before and after.** A table with the five strategies, the statement count for each, and a sentence on the pros and cons. Include a short snippet of the SQL log for `naive` showing the repeated query.
6. **Query plans.** The tables and short explanations described in section 8, with links to the files in `docs/`.
7. **Pagination.** When to use offset, when to use keyset, with your measurements.
8. Known limitations, stated honestly (no authentication, no idempotency keys on payments, no retry policy for the 409, simplified status model, sample data is synthetic).

## 12. Suggested build order

1. `pom.xml`, application class, H2 configuration, `V1` migration. Confirm the app starts and Hibernate validation passes.
2. Entities and repositories. Repository tests with a few rows.
3. Customer and account endpoints with validation and the exception handler.
4. Invoice issuing with the credit limit check and tests.
5. Payment application, the audit log hook, and the rollback test.
6. The optimistic locking test and the 409 mapping.
7. The overview endpoint with the `naive` strategy only, and a test that proves the 21 statements.
8. The four fixes, one at a time, each with its statement count test.
9. Offset and keyset pagination and their tests.
10. Docker Compose, `seed.sql`, the `V2` migration, and the query plan evidence.
11. README.

Run the tests after each step. Do not move on with a failing test.

## 13. Definition of done

- `mvn test` passes with no skipped tests, on H2.
- The application starts against PostgreSQL with the same migrations.
- The statement counts in section 7 are asserted by tests and match the table.
- Four plan files exist in `docs/` and the README explains each.
- No controller returns an entity. No controller or repository carries `@Transactional`.
- No `System.out` calls, no unused code, no commented-out code.
- The README is complete and its claims match the measurements.

## 14. Questions the author should be able to answer

- Why does the `naive` strategy issue 21 statements? Which line of code triggers each one?
- Why does a test that seeds and reads in the same transaction fail to show the problem?
- What is the difference between `JOIN FETCH`, `@EntityGraph` and `@BatchSize`? When would you choose each?
- Why can a projection be faster than any entity-based fix?
- What goes wrong when you combine a collection fetch join with `Pageable`?
- What does `@Transactional` actually do? What happens on a checked exception? What happens when a transactional method calls another one in the same class?
- What does READ COMMITTED prevent, and what can still happen under it?
- Two users pay the same invoice at the same moment. Walk through what happens in this application.
- Why is the composite index ordered `(account_id, due_date, id)`? What would a query plan look like if the order were different?
- Why does offset pagination get slower with depth and keyset pagination does not? What does keyset pagination give up?
- `outstanding_balance` is denormalised. What could make it wrong, and how would you detect and repair that?
