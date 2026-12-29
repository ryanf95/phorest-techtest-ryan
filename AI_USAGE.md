# AI Usage Log

This document records how AI tooling was used during this take-home exercise, including prompts/approaches that worked well, where AI went wrong, and where its output was steered or discarded.

## Setup & Scaffolding
- Used AI to summarise the candidate brief and scaffold the initial Maven Spring Boot starter project (`pom.xml`, `application.properties`, `README.md`, and `AI_USAGE.md` template).
- No domain logic, endpoints, or tests were generated during scaffolding.

## Design & Implementation Notes

### Design Decisions (Deliberate Ambiguities & Why)
Before writing domain code, I reviewed the brief's deliberate ambiguities with AI and weighed the trade-offs behind each choice:
- **Money representation (`long` minor units / pence):** Chose integer pence over `double`/`BigDecimal` to eliminate floating-point precision errors and `BigDecimal` scale/rounding pitfalls while keeping arithmetic fast, exact, and easy to guard against overflow.
- **Float accounting order (add `playCost` before payout):** Chose to credit `playCost` into the float *before* evaluating the spin payout because a real fruit machine accepts the player's coin before calculating winnings (so a jackpot pays out the updated float including that play's stake).
- **Shortfall rounding (`Math.ceilDiv`):** When a non-jackpot prize exceeds the float and the shortfall is not evenly divisible by `playCost`, chose ceiling division over floor division so players are never shortchanged on fractional shortfalls (matching fair gaming expectations).
- **Stateful machine-level `freePlaysAvailable`:** Considered keeping free plays stateless (returned on the spin response only) vs. tracking them on the machine. Chose stateful machine-level `freePlaysAvailable` because it models a physical fruit machine cabinet (no user accounts needed, yet the next spin automatically redeems a free play without increasing the float), delivers a complete end-to-end flow, and stays cleanly isolated in domain state so it can be moved to a per-user `PlayerWallet` if accounts are ever added.
- **Security & testability (OWASP A02 + deterministic tests):** Chose `SecureRandom` behind a `SlotSpinner` functional interface rather than `java.util.Random` / `ThreadLocalRandom` because predictable PRNGs are a security flaw in gaming payouts, while the interface lets unit tests supply deterministic spins without mocking frameworks.

### Part 1 — Core Game Logic (TDD)
- Used a strict Red → Green TDD flow with AI: wrote unit tests first (`ColourTest`, `SecureRandomSlotSpinnerTest`, `FruitMachineTest`), confirmed compilation failure, then implemented the pure domain classes (`Colour`, `SlotSpinner`, `SecureRandomSlotSpinner`, `PrizeType`, `SpinOutcome`, `FruitMachine`).
- **Why a `Colour` value object instead of an `enum`:** A closed 4-value `enum` would have required a breaking rewrite in Part 3 ("hundreds of colours"). An immutable `record Colour(String value)` with the four default constants keeps Part 1 readable and type-safe, normalises case/whitespace, enforces OWASP length/non-blank validation at the boundary, and scales seamlessly to arbitrary palettes.
- **Why pure Java in `domain/`:** Keeping `com.fruitmachine.domain` free of Spring/JPA annotations ensures fast millisecond unit tests and clean separation from persistence and web concerns.
- Verified all 21 tests pass (`ColourTest`, `SecureRandomSlotSpinnerTest`, `FruitMachineTest`, and `FruitMachineApplicationTests`).

### Part 2 — Payouts, Float Accounting & Shortfall Free Plays (TDD)
- Followed TDD (Red → Green): wrote failing tests first across `SpinAnalysisTest`, `PrizeEvaluatorTest`, and expanded `FruitMachineTest` (covering jackpot, full house with odd-float floor rounding, small prize, non-adjacent losing spins, exact & fractional shortfalls, free-play auto-redemption, free-play jackpot with zero float, and invalid money inputs), then implemented the production classes.
- **Why Strategy pattern (`PrizeRule` + `PrizeEvaluator`):** Instead of hard-coding an `if/else` chain inside `FruitMachine`, each prize (`JackpotRule`, `FullHouseRule`, `AdjacentMatchRule`) implements a focused `PrizeRule` evaluated in explicit priority order. This keeps rule precedence self-documenting and allows adding new prize rules without rewriting existing logic (Open/Closed Principle).
- **Why a single-pass $O(N)$ `SpinAnalysis`:** Pre-computing `allSame`, `allDistinct`, and `maxAdjacentRun` in one pass means every rule evaluates in $O(1)$ regardless of how many rules are added, and sets us up cleanly for Part 3's large slot counts. Once a duplicate colour is seen, the temporary `HashSet` is released early to save memory when `slotCount >> colourCount`.
- **Why overflow guards & strong exception safety (OWASP A04):** Used `Math.addExact` / `Math.multiplyExact` plus a `MAX_PLAY_COST_PENCE` bound to fail fast against integer overflow, and computed `updatedFloat` / `updatedFreePlays` locally before committing them to fields so an error mid-spin never leaves machine state half-mutated.
- Verified all 40 tests pass (`ColourTest`, `SecureRandomSlotSpinnerTest`, `SpinAnalysisTest`, `PrizeEvaluatorTest`, `FruitMachineTest`, and `FruitMachineApplicationTests`).

### Part 3 — Generalise & Scale (TDD)
- Followed TDD (Red → Green): wrote failing tests first in `MachineConfigTest`, `SpinAnalysisTest`, and `FruitMachineTest` covering variable `slotCount`, hundreds of colours (`500` colours), configurable `k` adjacent threshold, `k == slotCount` jackpot precedence, duplicate-colour rejection, OWASP bounds, and a 50,000-slot linear-time test, then implemented `MachineConfig`, updated `SpinAnalysis`, and refactored `FruitMachine` to consume `MachineConfig`.
- **Why an immutable `MachineConfig` record with explicit bounds (OWASP API4):** Grouping `slotCount`, `colours`, `smallPrizeAdjacentCount` (`k`), and `playCostPence` into one validated value object prevents invalid configurations from ever existing in memory. Capping `slotCount <= 100,000` and `colours.size() <= 10,000` protects against unbounded memory/CPU exhaustion attacks while still scaling far beyond the brief's requirements.
- **Why reject duplicate colours instead of silently deduplicating:** Allowing duplicates would skew spin probabilities; silently deduplicating would hide caller mistakes and shrink the palette unexpectedly. Failing fast with `IllegalArgumentException` makes the contract explicit and predictable.
- **Why the Pigeonhole Principle check in `SpinAnalysis`:** When `slotCount > paletteSize`, all slots cannot possibly be distinct. Passing `paletteSize` into `SpinAnalysis.analyse` lets us skip `HashSet` allocation altogether in that case, keeping evaluation $O(N)$ time and $O(1)$ auxiliary space even at 50,000+ slots.
- Verified all 54 tests pass (`FruitMachineTest`, including the 50,000-slot test, completes in ~85 ms).

### Part 4a — Persistence & Concurrency (TDD)
- Followed TDD (Red → Green): wrote failing tests first in `ColourListConverterTest` and `FruitMachineServiceIntegrationTest` (including a 20-thread parallel-play concurrency test), then implemented the `persistence` and `service` layers.
- **Why `PESSIMISTIC_WRITE` row locking instead of optimistic retries alone:** Under concurrent requests to the same machine, the primary hazard is lost updates on `floatPence` and `freePlaysAvailable`. Row-level `SELECT ... FOR UPDATE` (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) inside `@Transactional` serialises concurrent spins per machine ID without retry storms, while keeping `@Version` as defense in depth.
- **Why store `colours` as a JSON `CLOB` (`ColourListConverter`) instead of `@ElementCollection`:** With Part 3 supporting hundreds or thousands of colours, an `@ElementCollection` join table would emit hundreds/thousands of individual `INSERT`/`DELETE` statements per configuration update. Persisting a single JSON string array keeps config writes to one SQL statement, stays human-readable in the database, and has zero coupling to Jackson major versions.
- **Why map `FruitMachineEntity` ↔ `FruitMachine` explicitly:** Keeps all JPA annotations out of `com.fruitmachine.domain` so the core game engine stays pure Java and fast to unit test.
- Verified all 63 tests pass, including 20 concurrent threads incrementing the float cleanly from `1000` to `3000` with zero lost updates.

### Part 4b — REST API, Large-Payload Guard, Metrics & OWASP Hardening (TDD)
- Followed TDD (Red → Green): wrote failing tests first in `PlayResponseTest` and `FruitMachineControllerIntegrationTest` (covering all endpoints, default `k = 2`, Micrometer play/payout/free-play counters, large-payload auto-omission + override, RFC 7807 `ProblemDetail` errors, and Actuator endpoint exposure), then implemented the `web` package and security configuration.
- **Why smart `?includeSlots` payload protection:** Part 3 scales to tens of thousands of slots, which would produce multi-megabyte JSON responses over REST. Auto-omitting `slots` above `1,000` slots (while still returning `slotCount` and supporting explicit `?includeSlots=true|false`) balances normal usability with OWASP API4 protection.
- **Why RFC 7807 `ProblemDetail`, dev-only H2 console, and restricted Actuator (OWASP A05):** Ensures clients receive consistent structured errors without leaking stack traces or Jackson class names, prevents `/h2-console` from being exposed in default/prod runs, and restricts Actuator strictly to `health` and `metrics`.
- **Where AI's initial code went wrong (caught by TDD):** The initial `GlobalExceptionHandler` included a catch-all `@ExceptionHandler(Exception.class)` without handling Spring MVC's `NoResourceFoundException` (and `ErrorResponse` exceptions), which caused unexposed paths like `GET /actuator/env` to return `500 Internal Server Error` instead of `404 Not Found`. The Actuator security test caught this immediately, and `GlobalExceptionHandler` was fixed to handle `NoResourceFoundException` and Spring `ErrorResponse` cleanly.
- Verified all 71 tests pass across domain, persistence, concurrency, REST, validation, metrics, and Actuator security checks.
