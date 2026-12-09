# Trade Credit Decision Engine

A plain Java 17 application (using Lombok via `lib/lombok.jar`, no Maven/Spring Boot) that evaluates trade credit applications for business buyers using clean code, SOLID principles, and the Strategy & Factory patterns.

---

## Build, Test, and Run

### Prerequisites
- Java 17 or higher (`javac` and `java`)

### Commands
- **Compile:**
  ```bash
  javac -cp lib/lombok.jar -d out src/main/java/com/example/tradecredit/*.java src/test/java/com/example/tradecredit/*.java
  ```
- **Run tests:**
  ```bash
  java -cp out com.example.tradecredit.CreditEvaluatorTest
  ```
- **Run the interactive CLI:**
  ```bash
  java -cp out com.example.tradecredit.Main
  ```

---

## Package Structure

```
com.example.tradecredit/
├── Main.java            # Interactive CLI reading buyer details from stdin
├── Buyer.java           # Immutable @Value model (id, name, creditScore, annualRevenue, latePayments)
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
- **Immutable records (`Buyer`, `Decision`):**
  Uses Java `record`s with compact-constructor validation (`Buyer`) and static factory methods (`Decision.approved`, `Decision.review`, `Decision.declined`).

---

## How to Extend

1. **Add a new rule:**
   - Add a new static method in `CreditRules` returning a `CreditRule` lambda or implementation.
   - Pass it into `new CreditEvaluator(List.of(...))` in `Main` (or your caller).
   - No changes to `CreditEvaluator` are needed.
