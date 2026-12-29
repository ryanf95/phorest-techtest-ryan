# Fruit Machine Take-Home

A Spring Boot REST service implementing a configurable virtual Fruit Machine.

## Tech Stack
- Java 21
- Spring Boot 4.2.1 (Web MVC, Validation, Data JPA, H2, Actuator)
- SpringDoc OpenAPI / Swagger UI
- Maven Wrapper (`mvnw` / `mvnw.cmd`)
- JUnit 5

## Running the Project

### Start the service
```bash
# macOS / Linux
./mvnw spring-boot:run

# Windows
mvnw.cmd spring-boot:run
```

Once running:
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- H2 Console: `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:mem:fruitmachine`, user: `sa`, empty password)
- Health check: `http://localhost:8080/actuator/health`

### Run tests
```bash
# macOS / Linux
./mvnw test

# Windows
mvnw.cmd test
```

## API Endpoints
*(Document endpoints as you implement Part 4.)*

## Architecture & Engineering Decisions

- **Pure domain layer (`com.fruitmachine.domain`):** Core game rules, config validation, and payout arithmetic have zero Spring or JPA dependencies, keeping unit tests fast and decoupling business logic from persistence and HTTP concerns.
- **Money representation & rounding:** All monetary amounts are stored as `long` minor units (pence) rather than `double`/`BigDecimal` to avoid floating-point precision errors and scale traps. Half-float payouts (`Full House`) use exact integer floor division (`floatPence / 2`), keeping `payout + remainingFloat == updatedFloat` so money is never created or destroyed. Arithmetic uses `Math.addExact` / `Math.multiplyExact` with explicit upper bounds to prevent overflow.
- **Float accounting order:** On a paid spin, `playCost` is credited to the float *before* evaluating the spin payout (matching a physical machine accepting the stake before paying out). On a free spin, `playCost` is not added to the float.
- **Shortfall & free plays:** When a non-jackpot prize exceeds the float, the machine pays the remaining float (reducing it to `0`) and credits `Math.ceilDiv(shortfall, playCost)` free plays so the player is never shortchanged on fractional shortfalls. Free plays are tracked as `freePlaysAvailable` on the machine (modelling a physical cabinet without user accounts) and auto-redeemed on subsequent spins. Per the brief, shortfall free plays never apply to a Jackpot.
- **Prize evaluation precedence & O(N) scaling:** Rules are modelled as an extensible Strategy chain (`PrizeRule`: `JackpotRule` → `FullHouseRule` → `AdjacentMatchRule`) evaluated against a single-pass $O(N)$ `SpinAnalysis`. When `slotCount > colours.size()`, `SpinAnalysis` applies the Pigeonhole Principle to skip `HashSet` allocation altogether ($O(1)$ auxiliary space). Duplicate colours in configuration are rejected (case-insensitively) rather than silently deduplicated so spin probabilities are never distorted unexpectedly.
- **Security (OWASP):** Spins use `SecureRandom` behind a `SlotSpinner` interface (OWASP A02) for unpredictable production outcomes and deterministic unit tests. `MachineConfig` enforces explicit bounds (`slotCount <= 100,000`, `colours <= 10,000`, `Colour.MAX_LENGTH <= 64`) to guard against resource exhaustion (OWASP API4).
- **State management & concurrency:** *(To be documented in Part 4: JPA/H2 persistence with `PESSIMISTIC_WRITE` row locking inside `@Transactional` boundaries.)*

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
- **Production persistence, rate limiting & IaC:** Replace H2 with PostgreSQL + Flyway migrations, add API-gateway/Bucket4j rate limiting, and provision infrastructure via Terraform (ECS/EKS, managed RDS, Secrets Manager, GitHub OIDC deploys).

## AI Usage
See [AI_USAGE.md](AI_USAGE.md) for a log of how AI tooling was used, where it helped, and where output was adjusted or rejected.
