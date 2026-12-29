# Engineering Decisions, Spec Observations & Scaling

[Back to README](../README.md)

## Key Engineering Decisions (Deliberate Ambiguities)

| Area | Decision | Why |
|---|---|---|
| **Money representation** | `long` minor units (pence) | Eliminates floating-point precision bugs and `BigDecimal` scale traps; exact, fast integer math with `Math.addExact` / `Math.multiplyExact` overflow guards. |
| **Half-float rounding** | Integer floor division (`floatPence / 2`) | Guarantees `payout + remainingFloat == updatedFloat` on odd floats — money is never created or destroyed. |
| **Float accounting order** | Credit `playCost` **before** payout evaluation | Matches a physical machine accepting the player's stake before paying winnings (on free plays, `playCost` is not added). |
| **Shortfall rounding** | Ceiling division (`Math.ceilDiv(shortfall, playCost)`) | Ensures players are never shortchanged when a shortfall is not an exact multiple of `playCost`. Shortfall free plays explicitly never apply to a Jackpot. |
| **Free-play tracking** | Stateful `freePlaysAvailable` on machine | Models a physical pub fruit machine cabinet (no player accounts required, yet free plays automatically redeem on subsequent spins without growing the float) and stays isolated so it can move to a `PlayerWallet` later. |
| **Duplicate colours in config** | Reject case-insensitively (`400 Bad Request`) | Allowing duplicates silently distorts spin odds; silently deduplicating hides caller errors and shrinks their intended palette. |
| **Colour modelling** | `Colour` immutable value object (not closed `enum`) | Keeps Part 1 type-safe with 4 default constants while scaling seamlessly to hundreds/thousands of colours in Part 3 without breaking the API. |
| **Large JSON payloads** | Auto-omit `slots` above `1,000` slots (`?includeSlots` override) | Balances normal UX for small machines with OWASP API4 protection against multi-MB JSON responses on 50,000-slot machines. |
| **Persistence profiles** | H2 default + PostgreSQL 17 via `postgres` profile | Keeps `./mvnw spring-boot:run` and `./mvnw test` 100% self-contained while `docker compose up` runs real PostgreSQL with the identical Flyway migration. |
| **Git workflow** | Trunk-based commits on `main` | Keeps a readable, unsquashed TDD commit history for solo review; on a team, paired with short-lived branches, PR reviews, and required CI gates. |

---

## Spec Observations & Design Tensions

The implementation follows the candidate brief faithfully while noting six real-world tensions worth raising in production:

1. **Default payout table economics (281%+ RTP & unbounded free plays):**
   - On the default 4-slot, 4-colour machine ($4^4 = 256$ equally likely outcomes):
     - Jackpot: $4 / 256 = 1.56\%$
     - Full House: $24 / 256 = 9.38\%$
     - No adjacent match at all: $4 \times 3^3 = 108$ outcomes ($24$ Full House + $84$ losses = $32.81\%$ loss rate)
     - Small Prize ($\ge 2$ adjacent, excluding Jackpot): $256 - 108 - 4 = \mathbf{144 / 256 = 56.25\%}$
   - At `5 × playCost`, Small Prizes alone yield an expected return of $0.5625 \times 5 = \mathbf{2.8125\times}$ the play cost (**281.25% RTP** before Jackpot/Full House). Once `float == 0`, each free spin expects $+1.81$ net *new* free spins, causing unbounded free-play growth. Production machines require RTP validation, tuned multipliers/`k`, or non-compounding free plays.
2. **Full House under generalisation:** When `slotCount > colours.size()`, Full House is mathematically impossible (Pigeonhole Principle). Even when `colours.size() >= slotCount`, probability collapses rapidly as `slotCount` grows (Birthday Paradox) while Small Prize approaches 100% if `k` stays small.
3. **Machine-scoped vs. player-scoped credits:** The brief mentions crediting *"the player"* without defining player identity or auth. In a multi-user HTTP API, machine-scoped free plays would let caller B consume caller A's free plays — production requires an authenticated `PlayerWallet`.
4. **Mixing player & operator endpoints (OWASP A01):** Exposing machine reconfiguration (including `startingFloat`) on the same unauthenticated API as `/play` would let players manipulate payouts in production.
5. **Mutable balance vs. double-entry ledger:** Updating a single `floatPence` column fits this 4-hour scope, whereas regulated payment/gaming systems require an append-only ledger for auditability and reconciliation.
6. **Large JSON spin payloads:** Returning 50,000+ colour strings per HTTP response causes high bandwidth/serialisation overhead; mitigated here via `MAX_SLOT_COUNT` bounds and `?includeSlots`.

---

## Deliberate Omissions & Next Steps (Production & Distributed Scaling)

Intentionally omitted to keep the core focused within the 4-hour budget:

- **Authentication & RBAC (OWASP A01/A07):** Add OAuth2/JWT with Spring Security separating player endpoints (`/play`, `/state`) from admin/operator endpoints (`/admin/machines/{id}/config`, float top-ups).
- **Player wallets & `Idempotency-Key`:** Move free plays and balances to a per-user `PlayerWallet` and require `Idempotency-Key` headers on `POST /play` so network retries never double-charge or double-spin.
- **Append-only financial & spin ledger:** Persist immutable stake/payout/adjustment entries alongside the current balance in the same transaction.
- **Cloud IaC & rate limiting:** Add API-gateway / Bucket4j rate limiting and provision cloud infrastructure via Terraform (ECS/EKS, managed RDS PostgreSQL, Secrets Manager, GitHub OIDC deploys).
- **Distributed scaling — CAP Theorem & Orchestrated Saga + Transactional Outbox:**
  - **CAP choice:** Keep the money/float path strictly **CP** (single-writer row-locked primary DB, failing closed with `503` on partition rather than risking double-spends), while keeping analytics, compliance reporting, and dashboards **AP / eventually consistent** via async events.
  - **Saga when splitting services:** Inside a single DB, local ACID is strictly better than a Saga. When splitting into separate `WalletService` and `FruitMachineService` microservices, coordinate plays with an **Orchestrated Saga + Transactional Outbox** (relaying outbox events to Kafka partitioned by `machineId`):

```mermaid
flowchart LR
    Orchestrator["Play Saga Orchestrator"]
    Wallet["WalletService (CP - Player Balance)"]
    Machine["FruitMachineService (CP - Machine Float + Outbox)"]
    Kafka["Kafka (Partitioned by machineId)"]
    Audit["Ledger / Fraud / Analytics (AP - Eventual)"]

    Orchestrator -->|"1. ReserveStake (Idempotency-Key)"| Wallet
    Orchestrator -->|"2. ExecuteSpin (ACID + Outbox)"| Machine
    Orchestrator -.->|"On Step 2 failure: ReleaseStake"| Wallet
    Machine -->|"Outbox Relay"| Kafka
    Kafka -->|"3. SettlePayout (Forward Recovery + DLQ)"| Wallet
    Kafka --> Audit
```

  - *Key recovery nuance:* If `ExecuteSpin` fails before committing, use **backward compensation** (`ReleaseStake`). If `SettlePayout` fails *after* a winning spin has already committed and been revealed to the player, use **idempotent forward recovery** via Outbox/Kafka + DLQ — never roll back an already-won spin.
