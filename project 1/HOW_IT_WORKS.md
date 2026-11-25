# Project 1: Trade Credit Decision Engine (Simplified)

A beginner-to-intermediate Java 17 project that evaluates whether a business buyer should be approved for trade credit.

## Classes (5 Main + 1 Test)

1. **`Buyer`** (`src/main/java/com/example/tradecredit/Buyer.java`)
   - Holds the buyer's details: `id`, `name`, `creditScore`, `annualRevenue`, `requestedAmount`, and `latePayments`.
2. **`Decision`** (`src/main/java/com/example/tradecredit/Decision.java`)
   - Holds the evaluation result: `outcome` (`APPROVED`, `MANUAL_REVIEW`, or `DECLINED`), `approvedLimit`, and `reason`.
3. **`CreditEvaluator`** (`src/main/java/com/example/tradecredit/CreditEvaluator.java`)
   - Contains the business rules:
     - **Decline** if `creditScore < 500` or `latePayments >= 3`.
     - **Manual Review** if `requestedAmount` is more than 10% of `annualRevenue`.
     - **Manual Review** if `creditScore < 650` or `latePayments > 0`.
     - **Approve** if all checks pass.
4. **`CreditCase`** (`src/main/java/com/example/tradecredit/CreditCase.java`)
   - Connects a `Buyer` to a `Decision` under a `caseId`.
5. **`Main`** (`src/main/java/com/example/tradecredit/Main.java`)
   - Creates 3 sample buyers, runs them through `CreditEvaluator`, and prints the results.
6. **`CreditEvaluatorTest`** (`src/test/java/com/example/tradecredit/CreditEvaluatorTest.java`)
   - JUnit 5 tests verifying `APPROVED`, `MANUAL_REVIEW`, and `DECLINED` outcomes.

## How to Run

```bash
# Run tests
mvn test

# Run the demo application
mvn compile exec:java
```
