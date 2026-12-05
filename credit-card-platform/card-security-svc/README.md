# card-security-svc: Card Security Service

Part of the Z Bank credit card platform (HCL Hackathon use case). Spring Boot 3.5, Java 17.

Handles first-time login. It consumes `card.issued.v1` to store each card's first-time PIN (as a BCrypt hash), and lets the customer replace that PIN after proving card number, first-time PIN and identity document. It records the `PIN_GENERATED` audit entry, locks the card after 3 failed attempts, and publishes `card.pin.changed.v1`.

- **Port:** 8084
- **API contract:** [API_CONTRACT.md](API_CONTRACT.md)
- **Tables (Flyway `src/main/resources/db/migration`):** `card_pin`, `pin_audit`, `outbox_event`, `processed_event`
- **Kafka:** Consumes `card.issued.v1` · Produces `card.pin.changed.v1`

## Run locally

Requires JDK 17+, Maven 3.9+ and Docker.

```bash
docker compose -f local/docker-compose.infra.yml up -d
```

That starts PostgreSQL (all four databases), Kafka and Kafka UI on http://localhost:8090. Then:

```bash
mvn spring-boot:run
```

Swagger UI: http://localhost:8084/swagger-ui.html · Health: http://localhost:8084/actuator/health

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
docker build -t zbank/card-security-svc:1.0.0 .
```

## Configuration

| Variable | Default / notes |
|---|---|
| `DB_URL` | jdbc:postgresql://localhost:5432/card_security_db |
| `DB_USERNAME / DB_PASSWORD` | zbank / zbank |
| `KAFKA_BOOTSTRAP_SERVERS` | localhost:9092 |
| `HASH_PEPPER` | dev value; must match card-application-svc and card-issuance-svc |
| `security.pin.max-attempts` | 3 |
| `security.pin.lock-duration` | 24h |

A card can only change its PIN after card-issuance-svc has published `card.issued.v1` for it.

The default secrets in `application.yml` are for local development only. Supply real values through environment variables or a secret store.

## Package layout
```
common/web        correlation-id filter, RFC 7807 error handler, BusinessException
common/security   peppered SHA-256 hashing
common/messaging  event envelope, transactional outbox + publisher, idempotent consumer guard, DLT error handling
api               REST controllers and request/response records
domain            JPA entities and repositories
...               service logic (see source)
```
