# card-issuance-svc: Card Issuance Service

Part of the Z Bank credit card platform (HCL Hackathon use case). Spring Boot 3.5, Java 17.

Consumes `application.scored.v1` and approves the application or asks for more documents, using the score bands in `card_product`. On approval it generates a Luhn-valid 16-digit card number and a random first-time PIN, and publishes `card.application.decided.v1` and `card.issued.v1`, which carries hashes only. It marks the card `ACTIVE` when `card.pin.changed.v1` arrives.

- **Port:** 8083
- **API contract:** [API_CONTRACT.md](API_CONTRACT.md)
- **Tables (Flyway `src/main/resources/db/migration`):** `card_product` (seeded bands), `application_decision`, `credit_card` (number AES-GCM encrypted + peppered SHA-256), `outbox_event`, `processed_event`
- **Kafka:** Consumes `application.scored.v1`, `card.pin.changed.v1` · Produces `card.application.decided.v1`, `card.issued.v1`

## Run locally

Requires JDK 17+, Maven 3.9+ and Docker.

```bash
docker compose -f local/docker-compose.infra.yml up -d
```

That starts PostgreSQL (all four databases), Kafka and Kafka UI on http://localhost:8090. Then:

```bash
mvn spring-boot:run
```

Swagger UI: http://localhost:8083/swagger-ui.html · Health: http://localhost:8083/actuator/health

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
docker build -t zbank/card-issuance-svc:1.0.0 .
```

## Configuration

| Variable | Default / notes |
|---|---|
| `DB_URL` | jdbc:postgresql://localhost:5432/card_issuance_db |
| `DB_USERNAME / DB_PASSWORD` | zbank / zbank |
| `KAFKA_BOOTSTRAP_SERVERS` | localhost:9092 |
| `HASH_PEPPER` | dev value; must match card-security-svc |
| `CRYPTO_KEY` | dev value; Base64 32-byte AES key |
| `DEMO_LOG_CREDENTIALS` | false. Set to true only in local demos to log the generated card number and PIN (delivery is out of scope). |

To try first-time login locally, start with `DEMO_LOG_CREDENTIALS=true mvn spring-boot:run` and copy the card number and PIN from the `DEMO ONLY` log line.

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
