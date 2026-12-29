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
