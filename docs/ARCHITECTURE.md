# Architecture & Design

[Back to README](../README.md)

## Package Structure

The codebase enforces a strict boundary between pure game logic (`domain`) and Spring/JPA/HTTP infrastructure:

```text
src/main/java/com/fruitmachine/
├── FruitMachineApplication.java
├── domain/                  # Pure Java only (zero Spring / JPA imports)
│   ├── Colour.java          # Immutable, case/whitespace-normalised value object
│   ├── MachineConfig.java   # Validated config record (bounds, no duplicate colours)
│   ├── FruitMachine.java    # Core game state, float accounting & shortfall settlement
│   ├── SlotSpinner.java     # Functional interface for deterministic testing
│   ├── SecureRandomSlotSpinner.java
│   ├── PrizeType.java
│   ├── SpinOutcome.java
│   └── rule/                # Extensible Strategy chain
│       ├── SpinAnalysis.java         # Single-pass O(N) spin summary
│       ├── PrizeRule.java            # Functional rule interface
│       ├── PrizeEvaluationContext.java
│       ├── PrizeAward.java
│       ├── PrizeEvaluator.java       # Ordered rule priority evaluator
│       ├── JackpotRule.java
│       ├── FullHouseRule.java
│       └── AdjacentMatchRule.java
├── persistence/             # Spring Data JPA + Flyway (H2 / PostgreSQL)
│   ├── FruitMachineEntity.java
│   ├── FruitMachineRepository.java   # PESSIMISTIC_WRITE row lock
│   └── ColourListConverter.java      # JSON TEXT column converter
├── service/                 # Transactional use-case orchestration & metrics
│   ├── FruitMachineService.java
│   ├── DefaultMachineInitializer.java
│   ├── DomainConfiguration.java
│   ├── MachineSnapshot.java
│   └── MachineNotFoundException.java
└── web/                     # REST API, Bean Validation, OpenAPI & RFC 7807 errors
    ├── FruitMachineController.java
    ├── ConfigureMachineRequest.java
    ├── MachineStateResponse.java
    ├── PlayResponse.java
    ├── GlobalExceptionHandler.java
    └── OpenApiConfig.java
```

---

## `POST /play` Request Flow

```mermaid
sequenceDiagram
    participant Client
    participant Controller as FruitMachineController
    participant Service as FruitMachineService
    participant Repo as FruitMachineRepository
    participant Domain as FruitMachine
    participant Rules as SpinAnalysis & PrizeEvaluator
    participant DB as H2 / PostgreSQL

    Client->>Controller: POST /api/v1/machines/{id}/play
    Controller->>Service: play(id)
    Note over Service,DB: @Transactional boundary starts
    Service->>Repo: findByIdForUpdate(id)
    Repo->>DB: SELECT ... FROM fruit_machines WHERE id = ? FOR UPDATE
    DB-->>Repo: Locked row
    Service->>Domain: toDomain() & play()
    Domain->>Domain: Spin via SecureRandom & apply playCost or free play
    Domain->>Rules: Single-pass O(N) SpinAnalysis & PrizeRule chain
    Rules-->>Domain: Highest-priority PrizeAward
    Domain->>Domain: Settle payout, shortfall & freePlaysAvailable
    Domain-->>Service: SpinOutcome
    Service->>Repo: save(updatedEntity)
    Repo->>DB: UPDATE fruit_machines (float, free_plays, version)
    Note over Service,DB: Transaction commits & releases row lock
    Service->>Service: Record Micrometer metrics & audit log
    Service-->>Controller: SpinOutcome
    Controller-->>Client: 200 OK (PlayResponse JSON)
```

---

## Extensibility: Adding a New Prize Rule

Prize evaluation uses the **Strategy pattern** (`PrizeRule` + `PrizeEvaluator`) fed by a pre-computed `SpinAnalysis`:

1. **Explicit precedence:** `JackpotRule` → `FullHouseRule` → `AdjacentMatchRule` → `NONE`.
2. **Open/Closed Principle:** Adding a new rule (e.g., *"3 of the same colour anywhere"* or *"bonus colour"*) requires creating one new `PrizeRule` implementation and registering it in `PrizeEvaluator` — without modifying `FruitMachine` or existing rules.
3. **Deterministic testing:** Injecting `SlotSpinner` into `FruitMachine` lets every rule and edge case run deterministically in milliseconds without mocking frameworks.

---

## Algorithmic Scaling ($O(N)$) & Persistence Scaling

- **Single-pass $O(N)$ spin analysis (`SpinAnalysis`):** Computes `allSame`, `allDistinct`, and `maxAdjacentRun` in one linear scan over the slots, reused by every `PrizeRule` in $O(1)$.
- **Pigeonhole Principle optimisation:** When `slotCount > paletteSize`, all slots cannot possibly be distinct — `SpinAnalysis` skips allocating a `HashSet` altogether, running in **$O(N)$ time and $O(1)$ auxiliary space**. Even when `slotCount <= paletteSize`, the `HashSet` is released early as soon as the first duplicate colour is seen.
- **Avoiding JPA N+1 on large palettes:** `ColourListConverter` persists `colours` as a single JSON `TEXT` column instead of an `@ElementCollection` join table, keeping configuration writes for 500–10,000 colours to **1 SQL statement** (and avoiding PostgreSQL `@Lob`/`OID` mismatches under `ddl-auto=validate`).

---

## Concurrency & Database Migrations

- **Concurrency:** Concurrent plays on the same machine acquire a row-level `PESSIMISTIC_WRITE` lock inside `@Transactional`, serialising float and free-play updates per machine ID without retry storms, with `@Version` as defense in depth. Verified by a 20-thread integration test in `FruitMachineServiceIntegrationTest`.
- **Schema migrations:** Flyway manages `V1__create_fruit_machines_table.sql` (including SQL `CHECK` constraints) and Hibernate runs with `ddl-auto=validate`, guaranteeing the JPA entity and database schema match identically on both H2 and PostgreSQL 17.

---

## Test Suite (74 Tests)

| Layer | Test Classes | What's Verified |
|---|---|---|
| **Domain** | `ColourTest`, `SecureRandomSlotSpinnerTest`, `MachineConfigTest`, `SpinAnalysisTest`, `PrizeEvaluatorTest`, `FruitMachineTest` | Normalisation, bounds, duplicate rejection, all prize rules, odd-float floor rounding, exact/fractional shortfalls, free-play auto-redemption, jackpot shortfall exclusion, Pigeonhole optimisation, 50,000-slot linear-time spin |
| **Persistence** | `ColourListConverterTest` | Default & 500-colour JSON round-trips, escaping, malformed/trailing-comma rejection |
| **Service / Concurrency** | `FruitMachineServiceIntegrationTest` | Default seeding, 500-colour persistence, cross-transaction float/free-play updates, **20-thread concurrent `play()` zero-lost-update test** |
| **Web / Security** | `PlayResponseTest`, `GlobalExceptionHandlerTest`, `FruitMachineControllerIntegrationTest`, `FruitMachineApplicationTests` | All REST endpoints, large-payload auto-omission + override, Micrometer metrics, RFC 7807 errors (`400`/`404`/`409`/`500`), Actuator exposure, Flyway + Spring context boot |
