# Z Bank Credit Card Platform

Microservices for the HCL Hackathon "Credit Card Application" use case.
Design: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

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
cd customer-service && mvn spring-boot:run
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

Tests (no Docker needed, Kafka is embedded):

```bash
cd customer-service && mvn test
```
