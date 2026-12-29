# Fruit Machine Take-Home

A Spring Boot REST service implementing a configurable virtual Fruit Machine.

## Tech Stack
- Java 21
- Spring Boot 4.2.1 (Web MVC, Validation, Data JPA, Flyway, H2 / PostgreSQL, Actuator + Micrometer)
- SpringDoc OpenAPI / Swagger UI
- Docker / Docker Compose (non-root multi-stage build + PostgreSQL 17)
- GitHub Actions CI (Maven verify, Trivy CVE & misconfiguration scanning, CodeQL SAST, Dependabot)
- Maven Wrapper (`mvnw` / `mvnw.cmd`)
- JUnit 5

## Running the Project

### Option 1: Standalone (zero external setup — H2 + Flyway)
```bash
# macOS / Linux
./mvnw spring-boot:run

# Windows
mvnw.cmd spring-boot:run
```

### Option 2: Containerised with PostgreSQL (Docker Compose)
```bash
docker compose up --build
```
Starts PostgreSQL 17 and the Spring Boot service using the `postgres` profile, running the same Flyway migration (`V1__create_fruit_machines_table.sql`) with `spring.jpa.hibernate.ddl-auto=validate`.

Once running:
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health check: `http://localhost:8080/actuator/health`
- Metrics: `http://localhost:8080/actuator/metrics` (`fruitmachine.plays.total`, `fruitmachine.payout.pence.total`, `fruitmachine.freeplays.credited.total`)
- H2 Console *(disabled by default for OWASP A05; opt in with `--spring.profiles.active=dev`)*: `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:mem:fruitmachine`, user: `sa`, empty password)

### Run tests
```bash
# macOS / Linux
./mvnw test

# Windows
mvnw.cmd test
```

## API Endpoints
A `"default"` machine (`4` slots, `["black", "white", "green", "yellow"]`, `k = 2`, `playCostPence = 100`, `floatPence = 10000`) is seeded automatically on startup.

| Method & Path | Description |
|---|---|
| `GET /api/v1/machines` | List all configured machines |
| `GET /api/v1/machines/{id}` | Read current float, free plays, configuration, and `fullHousePossible` |
| `PUT /api/v1/machines/{id}` | Create or reconfigure a machine (resets float and free plays) |
| `POST /api/v1/machines/{id}/play` | Spin, evaluate, persist updated float/free plays, return outcome (`?includeSlots=true\|false` optional; auto-omitted above `1,000` slots) |

### Quick Examples
```bash
# Inspect default machine
curl -s http://localhost:8080/api/v1/machines/default

# Play the default machine
curl -s -X POST http://localhost:8080/api/v1/machines/default/play

# Configure a custom machine (6 slots, k = 3, £2.00 play cost, £50.00 starting float)
curl -s -X PUT http://localhost:8080/api/v1/machines/custom-1 \
  -H "Content-Type: application/json" \
  -d '{
    "slotCount": 6,
    "colours": ["black", "white", "green", "yellow", "red", "blue"],
    "smallPrizeAdjacentCount": 3,
    "playCostPence": 200,
    "startingFloatPence": 5000
  }'
```

## Architecture & Engineering Decisions

- **Pure domain layer (`com.fruitmachine.domain`):** Core game rules, config validation, and payout arithmetic have zero Spring or JPA dependencies, keeping unit tests fast and decoupling business logic from persistence and HTTP concerns.
- **Money representation & rounding:** All monetary amounts are stored as `long` minor units (pence) rather than `double`/`BigDecimal` to avoid floating-point precision errors and scale traps. Half-float payouts (`Full House`) use exact integer floor division (`floatPence / 2`), keeping `payout + remainingFloat == updatedFloat` so money is never created or destroyed. Arithmetic uses `Math.addExact` / `Math.multiplyExact` with explicit upper bounds to prevent overflow.
- **Float accounting order:** On a paid spin, `playCost` is credited to the float *before* evaluating the spin payout (matching a physical machine accepting the stake before paying out). On a free spin, `playCost` is not added to the float.
- **Shortfall & free plays:** When a non-jackpot prize exceeds the float, the machine pays the remaining float (reducing it to `0`) and credits `Math.ceilDiv(shortfall, playCost)` free plays so the player is never shortchanged on fractional shortfalls. Free plays are tracked as `freePlaysAvailable` on the machine (modelling a physical cabinet without user accounts) and auto-redeemed on subsequent spins. Per the brief, shortfall free plays never apply to a Jackpot.
- **Prize evaluation precedence & O(N) scaling:** Rules are modelled as an extensible Strategy chain (`PrizeRule`: `JackpotRule` → `FullHouseRule` → `AdjacentMatchRule`) evaluated against a single-pass $O(N)$ `SpinAnalysis`. When `slotCount > colours.size()`, `SpinAnalysis` applies the Pigeonhole Principle to skip `HashSet` allocation altogether ($O(1)$ auxiliary space). Duplicate colours in configuration are rejected (case-insensitively) rather than silently deduplicated so spin probabilities are never distorted unexpectedly.
- **Security (OWASP):** Spins use `SecureRandom` behind a `SlotSpinner` interface (OWASP A02) for unpredictable production outcomes and deterministic unit tests. `MachineConfig` enforces explicit bounds (`slotCount <= 100,000`, `colours <= 10,000`, `Colour.MAX_LENGTH <= 64`) to guard against resource exhaustion (OWASP API4).
- **State management, concurrency & observability:** Persisted via Spring Data JPA with Flyway schema migrations (`V1__create_fruit_machines_table.sql`, including database-level `CHECK` constraints) and `spring.jpa.hibernate.ddl-auto=validate`. Runs standalone on H2 by default (zero external dependencies) and switches cleanly to PostgreSQL 17 via the `postgres` Spring profile in `compose.yaml`. `ColourListConverter` stores palettes as a single JSON `TEXT` column (avoiding both `@ElementCollection` N+1 inserts and PostgreSQL `@Lob`/`OID` mismatches). Concurrent plays and reconfigurations acquire a row-level `PESSIMISTIC_WRITE` lock inside `@Transactional` (CP consistency on the money path, verified by a 20-thread integration test) with `@Version` as defense in depth. Structured SLF4J audit logs and Micrometer counters (`fruitmachine.plays.total`, `fruitmachine.payout.pence.total`, `fruitmachine.freeplays.credited.total`) are emitted on every spin.
- **Large JSON payload guard:** `POST /api/v1/machines/{id}/play` returns `slots` inline by default for machines with `<= 1,000` slots, and automatically omits `slots` (`slotsIncluded: false`, while always returning `slotCount`) above `1,000` slots unless explicitly overridden via `?includeSlots=true|false`.
- **Error handling (OWASP A05):** Centralised `@RestControllerAdvice` returns RFC 7807 `ProblemDetail` (`application/problem+json`) with structured validation errors and generic safe messages for malformed JSON or unexpected errors—never leaking stack traces or internal class names. H2 console is disabled by default (`dev` profile only) and Actuator exposes only `health` and `metrics`.

## Spec Observations & Design Tensions
The implementation follows the brief faithfully, while noting several real-world design tensions worth discussing for a production system:

1. **Default payout table economics (281%+ RTP & unbounded free plays):** On the default 4-slot, 4-colour machine ($4^4 = 256$ outcomes), Jackpot occurs $4/256$ ($1.56\%$), Full House $24/256$ ($9.38\%$), and Small Prize ($\ge 2$ adjacent, excluding Jackpot) $144/256$ ($56.25\%$). At `5 × playCost`, Small Prizes alone yield an expected return of $2.8125\times$ the play cost. Once the float hits `0`, free plays compound with an expected net gain of $+1.81$ free plays per spin. In a real product, RTP validation, tuned multipliers/`k`, or non-compounding free plays would be required.
2. **Full House probability under generalisation:** When `slotCount > colours.size()`, Full House is mathematically impossible (Pigeonhole Principle); even when `colours.size() >= slotCount`, probability collapses rapidly as `slotCount` grows (Birthday Paradox) while Small Prize approaches 100% if `k` stays small.
3. **Machine-scoped vs. player-scoped credits:** The brief mentions crediting *"the player"* without defining player identity or authentication. Tracking `freePlaysAvailable` on the machine faithfully models a single-user physical cabinet, whereas a multi-user HTTP service would need an authenticated `PlayerWallet` so another caller cannot consume someone else's free plays.
4. **Mixing player and operator endpoints (OWASP A01):** Exposing machine reconfiguration (including `startingFloat`) alongside `/play` without RBAC would allow any player to manipulate payouts in production.
5. **Mutable balance vs. double-entry ledger:** Updating a single `floatPence` field is appropriate for this scope, but production payment/gaming systems require an append-only transaction ledger for reconciliation and auditability.
6. **Large JSON spin payloads (Part 3 + Part 4 tension):** Returning tens of thousands of slot colours in every JSON response creates heavy bandwidth and serialisation overhead; bounded limits and an optional summary/omit-slots mode mitigate this.

## Deliberate Omissions & Next Steps
Intentionally omitted to stay focused within the 4-hour budget (and how I would extend the service for production):
- **Authentication & RBAC (OWASP A01/A07):** Add OAuth2/JWT with Spring Security, separating player endpoints (`/play`, `/state`) from admin/operator endpoints (`/admin/machines/{id}/config`, float top-ups).
- **Player wallets & idempotency:** Move free-play balances to a per-user `PlayerWallet` and require `Idempotency-Key` headers on `POST /play` so client retries never double-charge or double-spin.
- **Append-only spin & money ledger:** Record every stake, payout, float adjustment, and config version immutably alongside the current balance.
- **Production infrastructure & rate limiting:** Add API-gateway/Bucket4j rate limiting and provision cloud infrastructure via Terraform (ECS/EKS, managed RDS PostgreSQL, Secrets Manager, GitHub OIDC deploys).
- **Distributed scaling (CAP & Saga):** Keep the money/float path strictly **CP** (single-writer row-locked primary DB, failing closed on partition) while keeping analytics/reporting **AP** via async events. When splitting into separate `WalletService` and `FruitMachineService` microservices, replace single-DB ACID with an **Orchestrated Saga + Transactional Outbox** (`ReserveStake` → `ExecuteSpin` → `SettlePayout`), using backward compensation (`ReleaseStake`) if spin fails before commit and idempotent forward recovery if payout settlement fails after a spin result has been revealed.

## AI Usage
See [AI_USAGE.md](AI_USAGE.md) for a log of how AI tooling was used, where it helped, and where output was adjusted or rejected.
