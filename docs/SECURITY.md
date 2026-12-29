# Security & CI/CD

[Back to README](../README.md)

## OWASP Top 10 & API Security Controls

| Category | Control Implemented | Where |
|---|---|---|
| **A02 — Cryptographic Failures** | Uses `java.security.SecureRandom` behind `SlotSpinner` rather than predictable PRNGs (`Random` / `ThreadLocalRandom`). | `SecureRandomSlotSpinner.java` |
| **A03 — Injection** | Parameterised Spring Data JPA queries only (no dynamic SQL concatenation); strict `^[a-zA-Z0-9_-]{1,64}$` validation on `machineId`; Bean Validation + normalised `Colour` value objects. | `FruitMachineRepository.java`, `FruitMachineService.java`, `Colour.java` |
| **A04 — Insecure Design / Business Logic Integrity** | Exact `long` minor-unit math with `Math.addExact` / `Math.multiplyExact` overflow guards; strong exception safety in `play()`; row-level `PESSIMISTIC_WRITE` DB locking + `@Version` preventing concurrent float double-spends; SQL `CHECK` constraints in Flyway schema. | `FruitMachine.java`, `FruitMachineRepository.java`, `V1__create_fruit_machines_table.sql` |
| **A05 — Security Misconfiguration** | H2 console disabled by default (`dev` profile only); Actuator restricted strictly to `health,metrics`; default Spring error stack traces/messages disabled; RFC 7807 `ProblemDetail` never leaks Jackson or internal class names. | `application.properties`, `application-dev.properties`, `GlobalExceptionHandler.java` |
| **API4 — Unrestricted Resource Consumption** | Explicit upper caps on `slotCount` (`100,000`), `colours` (`10,000`), and colour name length (`64`); smart large-payload guard auto-omitting `slots` arrays above `1,000` slots unless explicitly requested; container memory limits (`512m`). | `MachineConfig.java`, `ConfigureMachineRequest.java`, `PlayResponse.java`, `compose.yaml` |
| **A06 — Vulnerable & Outdated Components** | Automated Trivy dependency & container CVE scanning + weekly Dependabot updates across Maven, Docker, and GitHub Actions. | `.github/workflows/ci.yml`, `.github/dependabot.yml` |
| **A09 — Security Logging & Monitoring** | Structured SLF4J audit logs for plays and config updates (using validated IDs only, preventing log injection) + Micrometer counters. | `FruitMachineService.java` |

---

## Container Hardening (`Dockerfile` & `compose.yaml`)

- **Multi-stage build:** Compiles with `eclipse-temurin:21-jdk-alpine` and copies only the fat JAR into a minimal `eclipse-temurin:21-jre-alpine` runtime image.
- **Non-root execution:** Runs as dedicated unprivileged `appuser` / `appgroup`.
- **Runtime restrictions (`compose.yaml`):** `read_only: true` root filesystem with `/tmp` `tmpfs`, `no-new-privileges:true`, `512m` memory limits, container `HEALTHCHECK`, and container-aware JVM memory (`-XX:MaxRAMPercentage=75.0`).

---

## Automated CI/CD & Supply-Chain Security (`.github/workflows/ci.yml`)

Every push and pull request to `main` runs three jobs with least-privilege `permissions: contents: read` and **every third-party GitHub Action pinned to a verified 40-character commit SHA** (protecting against mutable tag compromise such as CVE-2026-33634):

1. **Build & Test (JDK 21):** Runs `./mvnw verify` (74 unit, concurrency, MockMvc & Flyway schema-validation tests + JAR build).
2. **CVE Scan, Container Hardening & Live PostgreSQL Smoke Test:**
   - Trivy filesystem CVE scan (`CRITICAL,HIGH`, OWASP A06)
   - Trivy Dockerfile & Compose misconfiguration scan (`CRITICAL,HIGH`, OWASP A05)
   - Docker image build + Trivy container image CVE scan (`CRITICAL`)
   - Live `docker compose up -d --build --wait` against **PostgreSQL 17**, probing `/actuator/health`, seeded default machine state, `POST /play`, `PUT /machines/pg-smoke`, and custom `POST /play`, followed by clean teardown (`docker compose down -v`).
3. **CodeQL SAST:** Runs GitHub CodeQL (`java-kotlin`, `security-extended` query suite) to scan for OWASP Top 10 code patterns.
