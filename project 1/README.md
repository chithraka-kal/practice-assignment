# Trade Credit Decision Engine

A plain Java application that evaluates trade credit applications for business buyers. It fetches external credit reports, selects scoring rules tailored to the buyer's business segment, tallies scores across key risk dimensions, and guides each application through an explicit review lifecycle to reach an approval, referral, or decline decision.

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
- **Compile and run the demo:**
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
├── Main.java                          # End-to-end demo execution
├── domain/                            # Immutable domain models and outcomes
│   ├── Buyer.java                     # Buyer record with invariant validations
│   ├── CreditApplication.java         # Credit application record
│   ├── Decision.java                  # Outcome, approved limit, score, and reasons
│   ├── Outcome.java                   # Enum: APPROVE, REFER, DECLINE
│   ├── RuleResult.java                # Rule evaluation result and blocker indicator
│   └── Segment.java                   # Enum: SME, CORPORATE
├── bureau/                            # Credit bureau abstraction and vendor integration
│   ├── BureauReport.java              # Normalized credit report (0-100 score, insolvency)
│   ├── CreditBureau.java              # Normalized bureau client interface
│   ├── LegacyBureauAdapter.java       # Adapter translating legacy vendor responses
│   ├── LegacyBureauClient.java        # Simulated third-party legacy vendor SDK interface
│   └── LegacyRating.java              # Legacy rating model (300-850 raw score, CSV flags)
├── rules/                             # Scoring strategies and segment configuration
│   ├── CreditRule.java                # Strategy interface for credit evaluation rules
│   ├── PaymentHistoryRule.java        # Evaluates 12-month late payment counts
│   ├── ExposureRule.java              # Evaluates total exposure against annual revenue
│   ├── TradingHistoryRule.java        # Evaluates operational years in business
│   ├── BureauScoreRule.java           # Evaluates bureau score and insolvency flags
│   ├── RuleSet.java                   # Bundle of rules and segment decision thresholds
│   └── RuleSetFactory.java            # Factory creating RuleSets per segment
├── engine/                            # Decision engine
│   └── DecisionEngine.java            # Evaluates rules, calculates score, determines outcome
└── workflow/                          # Application state machine, repository, and service
    ├── ApplicationState.java          # State pattern interface defining legal transitions
    ├── ApplicationStates.java         # Package-private singleton state implementations
    ├── Status.java                    # Enum: SUBMITTED, UNDER_REVIEW, APPROVED, DECLINED
    ├── CreditCase.java                # Workflow context holding case lifecycle state
    ├── CaseRepository.java            # Repository interface for case persistence
    ├── InMemoryCaseRepository.java    # Thread-safe LinkedHashMap repository implementation
    └── CreditCaseService.java         # Orchestrates submission, evaluation, and resolution
```

---

## Design Decisions

### Design Patterns
- **Strategy Pattern (`CreditRule` & implementations):**
  - *Problem solved:* Allows individual risk scoring algorithms (payment history, exposure, trading history, bureau score) to be added, swapped, or tuned independently without modifying `DecisionEngine`.
  - *Alternative:* Hardcoding scoring formulas inside a monolithic method or `if/switch` blocks in `DecisionEngine`.
  - *Trade-off:* Introduces more classes and interface indirection, but yields highly cohesive, individually testable rules.
- **Factory Pattern (`RuleSetFactory`):**
  - *Problem solved:* Centralizes the selection of rule instances, segment parameters, and threshold score cutoffs (e.g., SME vs Corporate).
  - *Alternative:* Instantiating specific rule combinations within `DecisionEngine` or callers.
  - *Trade-off:* Adds a factory abstraction layer; however, it keeps `DecisionEngine` completely decoupled from concrete rule configurations.
- **Adapter Pattern (`LegacyBureauAdapter`):**
  - *Problem solved:* Translates an awkward external vendor contract (300–850 raw score, comma-delimited flags) into clean domain concepts (0–100 score, boolean `insolvent`), isolating external API changes.
  - *Alternative:* Changing vendor contracts (often impossible) or letting vendor models leak throughout the domain and scoring rules.
  - *Trade-off:* Requires mapping and clamping overhead, but safeguards domain integrity.
- **State Pattern (`ApplicationState`, `ApplicationStates`, `CreditCase`):**
  - *Problem solved:* Enforces valid lifecycle transitions (`SUBMITTED` -> `UNDER_REVIEW` -> `APPROVED`/`DECLINED`) directly through polymorphism, rendering illegal transitions (such as modifying an approved case) impossible.
  - *Alternative:* Maintaining a status field with `switch` statements and conditional checks across service methods.
  - *Trade-off:* More interfaces and state classes than a simple enum, but avoids dispersed state validation logic and prevents invalid state mutations.
- **Repository Pattern (`CaseRepository`, `InMemoryCaseRepository`):**
  - *Problem solved:* Decouples domain workflow orchestration (`CreditCaseService`) from the persistence mechanism.
  - *Alternative:* Directly managing persistence collections or database calls within `CreditCaseService`.
  - *Trade-off:* An extra interface layer, but allows switching from in-memory storage to JPA/JDBC/NoSQL without touching business logic.

### Architectural Decisions
- **`BigDecimal` for monetary amounts:**
  Binary floating-point types (`double`, `float`) suffer from rounding errors in base-10 arithmetic. Financial calculations must remain bit-exact, so `BigDecimal` is used with explicit scale and rounding modes (`RoundingMode.HALF_UP`).
- **Domain models as records:**
  Domain entities like `Buyer`, `CreditApplication`, `Decision`, and `RuleResult` represent immutable data carriers. Java records eliminate boilerplate (constructors, getters, `equals`, `hashCode`, `toString`) and enable invariant validation at construction via compact constructors.
- **Separation of blockers from scores:**
  A blocker represents a non-negotiable policy failure (e.g., active insolvency or excessive leverage). If blockers merely awarded zero points, a company with otherwise stellar metrics might still surpass the approval threshold. Separating blockers preserves the audit trail of the actual calculated score while guaranteeing an immediate decline.
- **Exhaustive switch without default branch in `RuleSetFactory`:**
  Omitting a `default` branch causes the Java compiler to enforce exhaustive matching over all enum constants. Adding a new `Segment` immediately produces a compile-time error until its corresponding rules and thresholds are explicitly defined.

---

## How to Extend

1. **Add a new scoring rule:**
   - Implement `CreditRule` (e.g., `DirectorReputationRule`).
   - Define rule logic in `evaluate(application, bureau)` and return a `RuleResult`.
   - Add the rule instance to the desired segment's list in `RuleSetFactory.forSegment(Segment)`.
   - No changes to `DecisionEngine` or domain types are needed.
2. **Add a new business segment:**
   - Add the value to `Segment` (e.g., `GOVERNMENT`).
   - Update `RuleSetFactory.forSegment(Segment)` to return the tailored `RuleSet` with appropriate thresholds and rules (the compiler will flag missing cases).
3. **Swap storage for a database:**
   - Create an implementation of `CaseRepository` (e.g., `PostgresCaseRepository`) backed by JDBC, jOOQ, or Hibernate.
   - Inject the new repository into `CreditCaseService`.
   - `CreditCaseService` requires zero modifications.

---

## Interview Questions & Answers

- **Why is `CreditRule` an interface and not an abstract class?**
  Rules share no common mutable state or shared logic; they only define a contract (`evaluate`). Java interfaces allow rules to remain pure functions of their inputs, avoid inheritance coupling, and allow mock or lambda substitutions during testing.
- **What would break if `DecisionEngine` created the rules itself?**
  It would violate the Single Responsibility and Open/Closed principles. The engine would be tightly coupled to concrete rules and parameter thresholds. Adding or modifying a rule would require changing the engine code, and testing the engine with isolated dummy rules would become difficult.
- **Why does a blocker not simply give zero points?**
  If a blocker only awarded zero points, an applicant scoring 25 + 25 + 25 + 0 = 75 would still pass an approval cutoff of 70 despite having a critical violation (such as being insolvent).
- **Why does the adapter exist instead of changing the vendor client?**
  Vendor SDKs and external APIs are third-party contracts outside our control. The Adapter isolates vendor quirks and protects the core domain model from external breaking changes.
- **What does the State pattern give you that an `enum` plus a `switch` would not? When would the enum be the better choice?**
  The State pattern collocates state-specific transition rules and invariants with the state itself, guaranteeing that invalid actions fail immediately without repetitive validation checks. An `enum` with a `switch` would be preferable if there were very few transitions, no behavior associated with states, or if states needed to be easily serialized and deserialized without behavior.
- **Why is `evaluate` not safe to run twice on the same case, and is that the right behaviour?**
  Calling `evaluate` invokes `creditCase.startReview()`. Once a case is under review or completed (`APPROVED` / `DECLINED`), transitioning from those states into review again is invalid in the domain lifecycle. An application represents a single credit request evaluated at a point in time; re-evaluating requires a new submission or an explicit appeal workflow.
- **How would you add a "government buyer" segment? Which files change?**
  1. Add `GOVERNMENT` to `com.example.tradecredit.domain.Segment`.
  2. Add the `case GOVERNMENT -> ...` branch in `com.example.tradecredit.rules.RuleSetFactory`.
  No other files need to change.
- **How would you move the repository to a database? What would change in the service?**
  Implement `CaseRepository` with database persistence (e.g., SQL tables for cases and decisions). The `CreditCaseService` depends solely on `CaseRepository` and requires zero changes.
- **What does integer division do to the bureau score, and does it matter here?**
  Integer division truncates fractional points (e.g., `54 * 25 / 100 = 1350 / 100 = 13`). For integer scoring models with small discrete thresholds, truncation is intentional, deterministic, and avoids floating-point anomalies.

---

## Known Limitations

- **No persistent storage:** The current repository implementation is in-memory (`InMemoryCaseRepository`) and resets when the process terminates.
- **No distributed concurrency / optimistic locking:** The in-memory repository uses thread synchronization, but in a distributed multi-instance deployment, database transactions and version locking would be required.
- **Illustrative scoring policy:** The score weights, ratio cutoffs, and thresholds are designed to demonstrate clean code and architecture, not real-world underwriting policy.
