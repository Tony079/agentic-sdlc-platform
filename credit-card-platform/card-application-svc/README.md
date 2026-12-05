# card-application-svc: Card Application Service

Part of the Z Bank credit card platform (HCL Hackathon use case). Spring Boot 3.5, Java 17.

Accepts new credit card applications (basic, employment and identity-document details), validates them, rejects duplicates, gets the credit score synchronously from **credit-rating-svc**, and publishes `application.scored.v1`. It also tracks each application's status by consuming `card.application.decided.v1`.

- **Port:** 8081
- **API contract:** [API_CONTRACT.md](API_CONTRACT.md)
- **Tables (Flyway `src/main/resources/db/migration`):** `customer`, `employment_detail`, `identity_document` (number AES-GCM encrypted + peppered SHA-256), `card_application`, `outbox_event`, `processed_event`
- **Kafka:** Produces `application.scored.v1` · Consumes `card.application.decided.v1`

## Run on its own (no Docker, no other services)

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=standalone
```

This uses an in-memory H2 database (console at http://localhost:8081/h2-console, JDBC URL `jdbc:h2:mem:card_application`, user `sa`). Credit scoring runs in-process with the same rules as credit-rating-svc. Kafka events are still written to the `outbox_event` table. To actually publish them, start Kafka on `localhost:9092` and run with `KAFKA_ENABLED=true`.

## Run locally (full setup)

Requires JDK 17+, Maven 3.9+ and Docker.

```bash
docker compose -f local/docker-compose.infra.yml up -d
```

That starts PostgreSQL (all four databases), Kafka and Kafka UI on http://localhost:8090. Then:

```bash
mvn spring-boot:run
```

Swagger UI: http://localhost:8081/swagger-ui.html · Health: http://localhost:8081/actuator/health

## Test

```bash
mvn test
```

Tests run against in-memory H2 (PostgreSQL mode) with the same Flyway migrations. No Docker is needed for them.

## Build a container image

```bash
mvn package -DskipTests
```

```bash
docker build -t zbank/card-application-svc:1.0.0 .
```

## Configuration

| Variable | Default / notes |
|---|---|
| `DB_URL` | jdbc:postgresql://localhost:5432/card_application_db |
| `DB_USERNAME / DB_PASSWORD` | zbank / zbank |
| `KAFKA_BOOTSTRAP_SERVERS` | localhost:9092 |
| `CREDIT_RATING_BASE_URL` | http://localhost:8082 |
| `HASH_PEPPER` | dev value; must match card-issuance-svc and card-security-svc |
| `CRYPTO_KEY` | dev value; Base64 32-byte AES key |
| `OUTBOX_PUBLISHER_ENABLED` | true |

credit-rating-svc must be running for `POST /api/v1/applications` to succeed. Otherwise the call returns 503 and nothing is saved.

The default secrets in `application.yml` are for local development only. Supply real values through environment variables or a secret store.

## Package layout
```
common/web        correlation-id filter, RFC 7807 error handler, BusinessException
common/security   peppered SHA-256 hashing, AES-GCM encryption
common/messaging  event envelope, transactional outbox + publisher, idempotent consumer guard, DLT error handling
api               REST controllers and request/response records
domain            JPA entities and repositories
...               service logic (see source)
```
