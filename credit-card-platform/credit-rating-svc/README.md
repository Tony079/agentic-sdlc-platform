# credit-rating-svc: Credit Rating Service

Part of the Z Bank credit card platform (HCL Hackathon use case). Spring Boot 3.5, Java 17.

Provides a customer's credit score. A score already on file (for example a bureau score loaded with `PUT`) is returned as is. Otherwise it is calculated from the number of cards held and the annual salary, then saved. Every evaluation is recorded in a history table.

- **Port:** 8082
- **API contract:** [API_CONTRACT.md](API_CONTRACT.md)
- **Tables (Flyway `src/main/resources/db/migration`):** `credit_score`, `credit_score_history`
- **Kafka:** None. This service is called synchronously over REST by card-application-svc.

## Run locally

Requires JDK 17+, Maven 3.9+ and Docker.

```bash
docker compose -f local/docker-compose.infra.yml up -d
```

That starts PostgreSQL (all four databases), Kafka and Kafka UI on http://localhost:8090. Then:

```bash
mvn spring-boot:run
```

Swagger UI: http://localhost:8082/swagger-ui.html · Health: http://localhost:8082/actuator/health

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
docker build -t zbank/credit-rating-svc:1.0.0 .
```

## Configuration

| Variable | Default / notes |
|---|---|
| `DB_URL` | jdbc:postgresql://localhost:5432/credit_rating_db |
| `DB_USERNAME / DB_PASSWORD` | zbank / zbank |

Only PostgreSQL is needed from the infrastructure compose file.

The default secrets in `application.yml` are for local development only. Supply real values through environment variables or a secret store.

## Package layout
```
common/web        correlation-id filter, RFC 7807 error handler, BusinessException
common/security   peppered SHA-256 hashing

api               REST controllers and request/response records
domain            JPA entities and repositories
...               service logic (see source)
```
