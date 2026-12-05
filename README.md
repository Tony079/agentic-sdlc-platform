# Z Bank Credit Card Platform

Microservices for the HCL Hackathon "Credit Card Application" use case.
Design: [docs/zbank/ARCHITECTURE.md](docs/zbank/ARCHITECTURE.md).

## Project structure

Maven multi-module Spring Boot project. Open the repository root in your IDE
(IntelliJ: File > Open > select the root `pom.xml` > Open as Project).

```
pom.xml                      parent POM (Spring Boot 3.3, Java 21), lists the modules
mvnw, mvnw.cmd, .mvn/        Maven wrapper (no local Maven install needed)
docker-compose.yml           local Kafka
customer-service/
  pom.xml
  src/main/java/com/zbank/customer/
    CustomerServiceApplication.java
    api/            REST controller + request/response DTOs
    service/        business logic, mapping, masking
    domain/         JPA entity and enums
    repository/     Spring Data repository
    event/          Kafka event + publisher
    config/         Kafka topic, clock, id generator beans
    exception/      exceptions + global error handler
  src/main/resources/application.yml
  src/test/java/... unit, web and embedded-Kafka tests
```

| Service | Status |
|---------|--------|
| `customer-service`: customer creation + `CustomerCreated` Kafka event | Implemented |
| `credit-rating-service`, `card-issuance-service`, `card-access-service`, `api-gateway` | Planned |

## customer-service

Java 21, Spring Boot 3.3, Spring Kafka, Spring Data JPA (H2 in memory), port 8081.

```bash
docker compose up -d kafka
```

```bash
./mvnw -pl customer-service spring-boot:run
```

```bash
curl -i -X POST localhost:8081/api/v1/customers -H 'Content-Type: application/json' -d '{
  "personalDetails": {"firstName": "Jane", "lastName": "Doe", "dateOfBirth": "1990-05-20",
                      "email": "jane.doe@example.com", "phone": "+14155550123",
                      "address": "1 Main Street, Springfield"},
  "employmentDetails": {"employmentType": "SALARIED", "employerName": "Acme Corp",
                        "annualSalary": 85000, "existingCardsCount": 1},
  "identityDocument": {"documentType": "PASSPORT", "documentNumber": "AB1234567"}
}'
```

Responses: `201` with `Location` header; `400` field validation errors; `409` duplicate email or
identity document; `422` business rule violation (under 18, missing employer). The event goes to
topic `zbank.customer.created.v1` with the customer id as key, after the database commit.

Tests (no Docker needed, Kafka is embedded). On Windows use `mvnw.cmd`:

```bash
./mvnw test
```
