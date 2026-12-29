# Virtual Fruit Machine Service

[![CI & Security](https://github.com/ryanf95/phorest-techtest-ryan/actions/workflows/ci.yml/badge.svg)](https://github.com/ryanf95/phorest-techtest-ryan/actions/workflows/ci.yml)

A configurable Spring Boot REST service implementing a virtual Fruit Machine with exact minor-unit float accounting, shortfall free plays, $O(N)$ generalised scaling, row-locked persistence, and automated security checks.

**Tech Stack:** Java 21 · Spring Boot 4.2.1 · Spring Data JPA · Flyway · H2 / PostgreSQL 17 · Actuator + Micrometer · SpringDoc OpenAPI · Docker Compose · GitHub Actions (Trivy + CodeQL + Dependabot)

---

## Architecture Overview

```mermaid
flowchart LR
    Client["HTTP Client / Swagger UI"]

    subgraph Web["web (REST & Validation)"]
        Controller["FruitMachineController (/api/v1/machines)"]
        Errors["GlobalExceptionHandler (RFC 7807)"]
    end

    subgraph Service["service (Transactions & Metrics)"]
        AppService["FruitMachineService (@Transactional + Micrometer)"]
    end

    subgraph Domain["domain (Pure Java - Zero Framework Imports)"]
        Machine["FruitMachine & MachineConfig"]
        Spinner["SlotSpinner (SecureRandom)"]
        Analysis["SpinAnalysis (Single-Pass O(N))"]
        Rules["PrizeEvaluator (Jackpot -> FullHouse -> AdjacentMatch)"]
    end

    subgraph Persistence["persistence (JPA & Flyway)"]
        Repo["FruitMachineRepository (PESSIMISTIC_WRITE)"]
        Converter["ColourListConverter (JSON TEXT)"]
        DB[("H2 Default / PostgreSQL 17")]
    end

    Client --> Controller
    Controller -.-> Errors
    Controller --> AppService
    AppService --> Machine
    Machine --> Spinner
    Machine --> Analysis
    Analysis --> Rules
    AppService --> Repo
    Repo --> Converter
    Converter --> DB
```

---

## Quick Start

### Option 1: Standalone (zero external setup — H2 + Flyway)
```bash
# macOS / Linux
./mvnw spring-boot:run

# Windows
mvnw.cmd spring-boot:run
```

### Option 2: Containerised with PostgreSQL 17 (Docker Compose)
```bash
docker compose up --build
```

### Run All Tests (74 unit, concurrency, Flyway & MockMvc tests)
```bash
# macOS / Linux
./mvnw verify

# Windows
mvnw.cmd verify
```

### Useful Local URLs
| Endpoint | URL |
|---|---|
| Swagger UI (interactive API docs) | `http://localhost:8080/swagger-ui.html` |
| Health Check | `http://localhost:8080/actuator/health` |
| Metrics (plays, payouts, free plays) | `http://localhost:8080/actuator/metrics` |
| H2 Console *(opt-in `--spring.profiles.active=dev` only)* | `http://localhost:8080/h2-console` |

---

## API at a Glance

A `"default"` machine (`4` slots, `["black","white","green","yellow"]`, `k = 2`, `100p` play cost, `10,000p` float) is seeded automatically on startup.

| Method & Path | Purpose |
|---|---|
| `GET /api/v1/machines` | List all configured machines |
| `GET /api/v1/machines/{id}` | Read current float, free plays, and configuration |
| `PUT /api/v1/machines/{id}` | Create or reconfigure a machine (resets float & free plays) |
| `POST /api/v1/machines/{id}/play` | Spin, evaluate, update float/free plays, return outcome |

```bash
curl -s -X POST http://localhost:8080/api/v1/machines/default/play
```

---

## Documentation

| Document | What's Inside |
|---|---|
| [**Architecture & Design**](docs/ARCHITECTURE.md) | Package layout, `POST /play` sequence diagram, `PrizeRule` Strategy extensibility, $O(N)$ scaling, concurrency locking, and test suite overview |
| [**Engineering Decisions & Trade-offs**](docs/DECISIONS.md) | How deliberate spec ambiguities were resolved, spec observations (including the 281% RTP math), deliberate omissions, and distributed scaling (CAP & Saga) |
| [**API Reference**](docs/API.md) | Full endpoint contracts, `curl` examples, large-payload guard (`?includeSlots`), RFC 7807 error responses, and Micrometer metrics |
| [**Security & CI/CD**](docs/SECURITY.md) | OWASP Top 10 / API Security controls, hardened non-root container setup, and SHA-pinned GitHub Actions pipeline (Trivy, CodeQL, PostgreSQL Compose smoke test) |
| [**AI Usage Log**](AI_USAGE.md) | Record of how AI tooling was used across Parts 1–4, where AI output was wrong (caught by tests/audits), and why key choices were made |
