# Project A: Trade Credit Decision Engine

Build guide for the developer (or coding agent) implementing this project.

## 1. Purpose

Build a small, plain Java application that decides whether to grant a trade credit limit to a buyer. The point of the exercise is not the business logic. It is to show clean code, SOLID principles, and the right use of design patterns, backed by unit tests. The person submitting this must be able to explain every class and every decision, so favour clarity over cleverness and keep each class small.

## 2. Constraints

- Java 17 or later (records, switch expressions, `List.toList()` on streams are used).
- Maven build, single module.
- JUnit 5 for tests. No other test libraries.
- No Spring, no database, no frameworks. Plain Java only.
- Use `BigDecimal` for all money. Never `double` or `float`.
- Base package: `com.example.tradecredit`.
- The build must pass with `mvn test` and the demo must run with `mvn compile exec:java` or a plain `java` command.

## 3. What the application does

1. A buyer (a company) submits a credit application asking for a limit.
2. The system fetches a credit report for the buyer from an external bureau.
3. The system picks a set of scoring rules based on the buyer's segment (SME or corporate).
4. Each rule awards points. The points are added up.
5. The total score, plus any blocking rule, produces one of three outcomes: approve, refer to a human analyst, or decline.
6. The application moves through a lifecycle: submitted, under review, approved or declined.
7. Applications are stored in a repository.

## 4. Patterns to demonstrate

Each pattern must be used because it solves a real problem here, and the README must say which problem.

| Pattern | Where | Problem it solves |
|---|---|---|
| Strategy | `CreditRule` and its four implementations | Each scoring rule can change or be added without touching the engine |
| Factory | `RuleSetFactory` | Chooses the right rules and thresholds for a segment in one place |
| Adapter | `LegacyBureauAdapter` | Converts the vendor's awkward response into the format the engine uses |
| State | `ApplicationState` and four states, `CreditCase` as the context | Keeps lifecycle rules out of `if` chains and makes illegal transitions impossible |
| Repository | `CaseRepository` and `InMemoryCaseRepository` | Hides storage from the service, so a database could replace it later |

SOLID mapping to mention in the README:

- Single responsibility: each rule scores one thing, the engine only combines results, the service only orchestrates.
- Open/closed: a new rule or a new segment is added without editing `DecisionEngine`.
- Liskov: any `CreditRule` or `CreditBureau` can be swapped in without breaking the engine.
- Interface segregation: `CreditBureau` has one method, `CaseRepository` only has what the service needs.
- Dependency inversion: `DecisionEngine` depends on `CreditBureau` and `RuleSetFactory`, never on a concrete rule or the vendor client.

## 5. Project layout

```
trade-credit-engine/
  pom.xml
  README.md
  src/main/java/com/example/tradecredit/
    Main.java
    domain/      Segment, Buyer, CreditApplication, Outcome, Decision, RuleResult
    bureau/      CreditBureau, BureauReport, LegacyBureauClient, LegacyRating, LegacyBureauAdapter
    rules/       CreditRule, PaymentHistoryRule, ExposureRule, TradingHistoryRule,
                 BureauScoreRule, RuleSet, RuleSetFactory
    engine/      DecisionEngine
    workflow/    Status, ApplicationState, ApplicationStates, CreditCase,
                 CaseRepository, InMemoryCaseRepository, CreditCaseService
  src/test/java/com/example/tradecredit/   (mirrors the main packages)
```

## 6. Domain model

All domain types are immutable records with validation in the compact constructor.

- `Segment`: enum with `SME` and `CORPORATE`.
- `Buyer`: `id`, `name`, `taxId`, `segment`, `yearsTrading` (int), `annualRevenue` (BigDecimal), `existingExposure` (BigDecimal), `latePaymentsLast12Months` (int). Reject nulls, negative years, negative late payments, negative exposure.
- `CreditApplication`: `id`, `buyer`, `requestedLimit`. Reject nulls and a requested limit of zero or less.
- `Outcome`: enum with `APPROVE`, `REFER`, `DECLINE`.
- `Decision`: `outcome`, `approvedLimit`, `totalScore`, `reasons` (list of strings, copied defensively). Static factories `approve(limit, score, reasons)`, `refer(score, reasons)`, `decline(score, reasons)`. Approved limit is the requested limit for approve and zero otherwise.
- `RuleResult`: `ruleName`, `points`, `maxPoints`, `reason`, `blocker` (boolean). Static factories `scored(...)` and `blocked(...)`. A blocked result has zero points.

## 7. Credit bureau and the Adapter

The engine needs a report in our format. The vendor returns a different format and we cannot change their interface.

Our side:

- `BureauReport(int score, boolean insolvent)`. Score must be 0 to 100, otherwise throw `IllegalArgumentException`.
- `CreditBureau` interface with one method: `BureauReport reportFor(String taxId)`.

Vendor side (simulates a third-party SDK):

- `LegacyRating(int rawScore, String flags)`. Raw score runs from 300 to 850. Flags is a comma-separated string such as `"LIEN,INSOLVENCY"`, and may be empty or null.
- `LegacyBureauClient` interface with `LegacyRating fetchRating(String taxId)`.

`LegacyBureauAdapter implements CreditBureau` and takes a `LegacyBureauClient` in its constructor.

- Score conversion: clamp the raw score to 300..850, then `(clamped - 300) * 100 / 550` using integer division.
- Insolvent is true if any flag, after trimming and ignoring case, equals `INSOLVENCY`. Null or blank flags mean not insolvent.

Expected conversions: 300 gives 0, 575 gives 50, 600 gives 54, 800 gives 90, 850 gives 100, 900 gives 100 (clamped), 200 gives 0 (clamped).

## 8. Rules (Strategy)

```java
public interface CreditRule {
    int MAX_POINTS = 25;
    RuleResult evaluate(CreditApplication application, BureauReport bureau);
}
```

Every rule is worth at most 25 points, so four rules total 100. A rule can also return a blocker, which forces a decline regardless of the total.

### PaymentHistoryRule

Constructor takes `blockAtLatePayments`.

| Late payments in last 12 months | Result |
|---|---|
| `>= blockAtLatePayments` | Blocker, 0 points |
| 0 | 25 points |
| 1 or 2 | 15 points |
| 3 or more (below the block level) | 5 points |

### ExposureRule

Constructor takes `comfortableRatio` and `maxRatio` as `BigDecimal`.

- If annual revenue is zero or less, return a blocker.
- `ratio = (existingExposure + requestedLimit) / annualRevenue`, scale 4, `RoundingMode.HALF_UP`.
- `ratio > maxRatio`: blocker.
- `ratio <= comfortableRatio`: 25 points.
- Otherwise: 12 points.
- The reason text should show the ratio as a percentage, for example "Total exposure is 20.0% of annual revenue".

### TradingHistoryRule

| Years trading | Points |
|---|---|
| 10 or more | 25 |
| 5 to 9 | 18 |
| 2 to 4 | 10 |
| 0 or 1 | 3 |

### BureauScoreRule

- If the bureau report says insolvent: blocker.
- Otherwise points = `score * 25 / 100` using integer division (so a score of 54 gives 13).

## 9. Rule sets and the Factory

`RuleSet` is a record holding `List<CreditRule> rules`, `approveAt` and `referAt`. Copy the list defensively. Throw if `referAt > approveAt`.

`RuleSetFactory.forSegment(Segment)` returns the rule set using a switch expression with no default branch, so adding a new segment forces a compile error until it is handled.

| | SME | Corporate |
|---|---|---|
| Payment history block level | 4 late payments | 6 late payments |
| Exposure comfortable ratio | 0.10 | 0.20 |
| Exposure maximum ratio | 0.25 | 0.50 |
| Trading history rule | same | same |
| Bureau score rule | same | same |
| Approve at | 70 | 65 |
| Refer at | 50 | 45 |

The class must be non-final (or replaced by an interface) so tests can substitute a fake.

## 10. Decision engine

`DecisionEngine(CreditBureau bureau, RuleSetFactory factory)` with one public method `Decision decide(CreditApplication application)`.

Algorithm:

1. Get the bureau report using the buyer's tax ID.
2. Get the rule set for the buyer's segment.
3. Evaluate every rule and collect the results.
4. Sum the points. Build one reason string per rule in the form `"<rule name>: <reason> (<points>/<max>)"`.
5. If any result is a blocker, return a decline.
6. If total is at least `approveAt`, return an approval for the full requested limit.
7. Else if total is at least `referAt`, return a referral.
8. Otherwise return a decline.

The engine must not contain any rule-specific logic and must not reference a concrete rule class.

## 11. Application lifecycle (State)

Statuses: `SUBMITTED`, `UNDER_REVIEW`, `APPROVED`, `DECLINED`.

Legal transitions:

```
SUBMITTED --startReview--> UNDER_REVIEW
UNDER_REVIEW --approve--> APPROVED
UNDER_REVIEW --decline--> DECLINED
```

Everything else is illegal and throws `IllegalStateException` with a message such as "Cannot approve a case that is SUBMITTED". APPROVED and DECLINED are final.

Structure:

- `ApplicationState` interface with `status()` and default methods `startReview()`, `approve()`, `decline()` that throw by default. Each state overrides only the transitions it allows and returns the next state.
- `ApplicationStates` (package-private) holds the four state implementations as shared instances.
- `CreditCase` is the context. It holds the application, the current state and the last decision. Its `startReview()`, `approve()` and `decline()` methods delegate to the state and store the returned state. It exposes `id()`, `application()`, `status()`, `lastDecision()` (as `Optional`) and `recordDecision(Decision)`.

## 12. Repository and service

`CaseRepository`: `save(CreditCase)`, `findById(String)` returning `Optional`, `findByStatus(Status)` returning a list.

`InMemoryCaseRepository`: backed by a `LinkedHashMap` so insertion order is kept.

`CreditCaseService(DecisionEngine, CaseRepository)`:

- `submit(application)`: throws `IllegalArgumentException` if the ID already exists, otherwise creates a case in `SUBMITTED` and saves it.
- `evaluate(id)`: loads the case (throws `NoSuchElementException` if missing), calls `startReview()`, runs the engine, records the decision, then applies it. Approve moves to `APPROVED`, decline moves to `DECLINED`, refer leaves the case in `UNDER_REVIEW`. Saves and returns the case.
- `resolveReferral(id, boolean approve)`: an analyst's decision on a referred case. Calls `approve()` or `decline()` on the case. Illegal if the case is not under review.

## 12a. Demo

`Main` wires everything together with a stub `LegacyBureauClient` (a lambda over a `Map` of tax ID to `LegacyRating`), submits three applications, evaluates them, and prints the status, the score and each reason line. The three applications should be the approve, refer and decline scenarios in section 13.

## 13. Reference scenarios

Use these as test data. All use the SME segment. The numbers are worked out by hand and have been checked against a reference implementation, so the code should reproduce them exactly.

| Scenario | Years | Revenue | Existing exposure | Late | Requested | Raw bureau score / flags | Points (payment + exposure + trading + bureau) | Outcome |
|---|---|---|---|---|---|---|---|---|
| Strong buyer | 12 | 5,000,000 | 100,000 | 0 | 200,000 | 800 / none | 25 + 25 + 25 + 22 = 97 | Approve, limit 200,000 |
| Borderline buyer | 3 | 1,000,000 | 50,000 | 2 | 150,000 | 600 / none | 15 + 12 + 10 + 13 = 50 | Refer |
| Insolvent buyer | 6 | 2,000,000 | 0 | 0 | 100,000 | 500 / `INSOLVENCY` | 25 + 25 + 18 + 0 = 68 | Decline (blocker, despite 68 points) |
| Weak buyer | 1 | 1,000,000 | 100,000 | 3 | 150,000 | 350 / none | 5 + 12 + 3 + 2 = 22 | Decline (no blocker) |
| Over-exposed buyer | 10 | 1,000,000 | 200,000 | 0 | 100,000 | 800 / none | exposure ratio 0.30 is above 0.25 | Decline (blocker) |

## 14. Tests

JUnit 5, one test class per production class where it makes sense. Test names should read as sentences, for example `declinesWhenBureauReportsInsolvency`. Each test checks one behaviour. No test should depend on another.

Use a small test helper (for example `Fixtures`) to build buyers and applications so tests stay short. Use a lambda for `CreditBureau` and for `LegacyBureauClient` rather than a mocking library.

Minimum coverage:

- Adapter: the conversion table in section 7, clamping at both ends, flag parsing (`"LIEN,INSOLVENCY"` true, `"LIEN"` false, empty string false, null false, lowercase `insolvency` true, spaces around flags).
- `BureauReport`: rejects scores below 0 and above 100.
- `PaymentHistoryRule`: 0, 1, 2, 3 late payments, the block level, and that SME blocks at 4 while corporate allows 5.
- `ExposureRule`: exactly at the comfortable ratio (25 points), just above it (12), exactly at the maximum (12), just above it (blocker), zero revenue (blocker).
- `TradingHistoryRule`: each band and each boundary (1, 2, 4, 5, 9, 10 years).
- `BureauScoreRule`: score 0, 54, 100, and insolvent.
- `RuleSetFactory`: SME and corporate thresholds and rule counts differ as in section 9. `RuleSet` rejects `referAt > approveAt`.
- `DecisionEngine`: all five scenarios in section 13. Threshold boundaries (score exactly at `approveAt`, one below, exactly at `referAt`, one below) using a fake `RuleSetFactory` that returns a rule giving a fixed number of points. A blocker overrides a high total. Reasons list has one entry per rule.
- State: every legal transition, every illegal transition (including anything from `APPROVED` and `DECLINED`), and the exception message.
- `InMemoryCaseRepository`: save and find, unknown ID returns empty, `findByStatus`.
- `CreditCaseService`: approve flow ends `APPROVED`, decline flow ends `DECLINED`, refer flow stays `UNDER_REVIEW` and can then be resolved either way, duplicate submit throws, evaluating an unknown ID throws, evaluating the same case twice throws, resolving a case that is not under review throws.

## 15. README requirements

The README is part of the assignment. Keep it short and written in plain, direct language. It must contain:

1. What the project does, in a few sentences.
2. How to build, test and run it.
3. The package structure.
4. A "Design decisions" section. For each pattern, one short paragraph covering what problem it solves here, what the alternative would have been, and what it costs. Also cover: why money uses `BigDecimal`, why domain types are records, why blockers are separate from scores, and why the factory switch has no default branch.
5. A short "How to extend" section: add a new rule, add a new segment, swap the in-memory repository for a database.
6. Known limitations, stated honestly (no persistence, no concurrency control, scoring numbers are illustrative and not real credit policy).

## 16. Suggested build order

1. `pom.xml`, domain records, and their validation tests.
2. Bureau interfaces, `LegacyBureauAdapter`, adapter tests.
3. The four rules with tests, one at a time.
4. `RuleSet`, `RuleSetFactory`, tests.
5. `DecisionEngine`, tests for all scenarios and boundaries.
6. State classes and `CreditCase`, tests for transitions.
7. Repository and `CreditCaseService`, tests.
8. `Main` demo.
9. README.

Run `mvn test` after each step. Do not move on with a failing test.

## 17. Definition of done

- `mvn test` passes with no skipped tests.
- Every scenario in section 13 produces the stated result.
- `Main` runs and prints three results with reasons.
- No class does more than one job, and no method is longer than about 20 lines.
- No commented-out code, no unused imports, no `System.out` outside `Main`.
- The README is complete and its decisions match the code.

## 18. Questions the author should be able to answer

These are the kind of questions to expect when explaining the project. Make sure the code and README give a clear answer to each.

- Why is `CreditRule` an interface and not an abstract class?
- What would break if `DecisionEngine` created the rules itself?
- Why does a blocker not simply give zero points?
- Why does the adapter exist instead of changing the vendor client?
- What does the State pattern give you that an `enum` plus a `switch` would not? When would the enum be the better choice?
- Why is `evaluate` not safe to run twice on the same case, and is that the right behaviour?
- How would you add a "government buyer" segment? Which files change?
- How would you move the repository to a database? What would change in the service?
- What does integer division do to the bureau score, and does it matter here?
