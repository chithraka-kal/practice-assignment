# Project 2: Credit Account API (Simplified)

A beginner-to-intermediate Spring Boot 3 REST API that manages customer credit accounts using an in-memory H2 database and Spring Data JPA.

## Classes (5 Main + 1 Test)

1. **`CreditAccountApplication`** (`src/main/java/com/example/creditaccount/CreditAccountApplication.java`)
   - The Spring Boot entry point (`@SpringBootApplication`).
2. **`CreditAccount`** (`src/main/java/com/example/creditaccount/CreditAccount.java`)
   - JPA `@Entity` representing a database table with `id`, `customerName`, `creditLimit`, and `balance`.
3. **`CreditAccountRepository`** (`src/main/java/com/example/creditaccount/CreditAccountRepository.java`)
   - Extends `JpaRepository<CreditAccount, Long>` to automatically provide database CRUD operations.
4. **`CreditAccountService`** (`src/main/java/com/example/creditaccount/CreditAccountService.java`)
   - Contains the business logic:
     - `createAccount(...)` — creates a new account with a `0` balance.
     - `getAllAccounts()` / `getAccount(id)` — reads accounts from the database.
     - `charge(id, amount)` — adds to `balance` if it does not exceed `creditLimit`.
     - `pay(id, amount)` — subtracts from `balance` (minimum `0`).
5. **`CreditAccountController`** (`src/main/java/com/example/creditaccount/CreditAccountController.java`)
   - Exposes HTTP endpoints under `/api/accounts`:
     - `POST /api/accounts?customerName=Acme&creditLimit=1000`
     - `GET /api/accounts`
     - `GET /api/accounts/{id}`
     - `POST /api/accounts/{id}/charge?amount=250`
     - `POST /api/accounts/{id}/pay?amount=100`
6. **`CreditAccountControllerTest`** (`src/test/java/com/example/creditaccount/CreditAccountControllerTest.java`)
   - Spring Boot test verifying account creation, charging, paying, and credit-limit enforcement.

## How to Run

```bash
# Run tests
mvn test

# Start the API server (runs on http://localhost:8080)
mvn spring-boot:run
```
