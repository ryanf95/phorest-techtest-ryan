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
*(Record key design choices, how you resolved deliberate ambiguities in the spec, and trade-offs here.)*

- **Money representation & rounding:** TBD
- **Float accounting order (play cost vs payout):** TBD
- **Shortfall & free plays:** TBD
- **Prize evaluation precedence & O(N) scaling:** TBD
- **State management & concurrency:** TBD

## Deliberate Omissions & Next Steps
*(Note anything intentionally left out within the 4-hour budget and what you would tackle next.)*

## AI Usage
See [AI_USAGE.md](AI_USAGE.md) for a log of how AI tooling was used, where it helped, and where output was adjusted or rejected.
