# Trade Credit Decision Engine

A plain Java application that evaluates trade credit applications for business buyers using clean code, SOLID principles, and the Strategy & Factory patterns.

---

## Build, Test, and Run

### Prerequisites
- Java 17 or higher
- Apache Maven 3.8+

### Commands
- **Run all tests:**
  ```bash
  mvn test
  ```
- **Compile and run the interactive CLI:**
  ```bash
  mvn compile exec:java
  ```
- **Package and run directly with `java`:**
  ```bash
  mvn package
  java -cp target/trade-credit-engine-1.0.0-SNAPSHOT.jar com.example.tradecredit.Main
  ```

---

## Package Structure

```
com.example.tradecredit/
├── Main.java            # Interactive CLI reading buyer details from stdin
├── Buyer.java           # Buyer data model (id, name, creditScore, annualRevenue, requestedAmount, latePayments)
├── Decision.java        # Immutable record (Outcome, approvedLimit, reason) with factory methods
├── CreditRule.java      # Strategy interface: check(Buyer, BigDecimal) -> Optional<Decision>
├── CreditRules.java     # Factory providing credit rule implementations
└── CreditEvaluator.java # Evaluates a Buyer against an ordered list of CreditRule strategies
```

---

## Design Decisions

- **Strategy Pattern (`CreditRule` & `CreditEvaluator`):**
  Individual risk checks (`minimumScore`, `latePayments`, `exposureCap`, `borderline`) implement `CreditRule`. `CreditEvaluator` executes an injected `List<CreditRule>` and returns the first matching `Decision`, or `Decision.approved(amount)` if none trigger.
- **Factory Pattern (`CreditRules`):**
  Centralizes rule creation in static factory methods (`CreditRules.minimumScore()`, `CreditRules.latePayments()`, `CreditRules.exposureCap()`, `CreditRules.borderline()`).
- **`BigDecimal` for monetary amounts:**
  Financial calculations (`annualRevenue`, `requestedAmount`, `approvedLimit`) use `BigDecimal` to avoid floating-point rounding errors.
- **Immutable `Decision` record:**
  `Decision` is a Java `record` with an `Outcome` enum (`APPROVED`, `MANUAL_REVIEW`, `DECLINED`) and static factory methods (`approved`, `review`, `declined`).

---

## How to Extend

1. **Add a new rule:**
   - Add a new static method in `CreditRules` returning a `CreditRule` lambda or implementation.
   - Pass it into `new CreditEvaluator(List.of(...))` in `Main` (or your caller).
   - No changes to `CreditEvaluator` are needed.
