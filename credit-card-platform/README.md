# Z Bank — Credit Card Platform (Microservices, Java 17, Spring Boot 3, Kafka)

Solution for the **HCL Hackathon use case "Credit Card Application"**.
The full microservice architecture is in **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)**; this repository implements the **Customer Service**.

```
credit-card-platform/
├── docs/ARCHITECTURE.md          # architecture, event flow, topics, design decisions
├── docker-compose.yml            # Kafka (KRaft) + Kafka UI + customer-service
├── scripts/simulate-downstream.sh# plays Credit Rating + Card Service events for the demo
└── customer-service/             # Spring Boot microservice (implemented)
    ├── src/main/java/com/zbank/customer/
    │   ├── controller/   REST API
    │   ├── dto/          request/response records + Bean Validation
    │   ├── validation/   custom @ValidDocumentNumber
    │   ├── service/      use cases + business rules
    │   ├── domain/       JPA entities, state machine
    │   ├── repository/   Spring Data JPA
    │   ├── kafka/        producer (after-commit relay) + consumers
    │   ├── config/       topics, retry/DLT error handler, OpenAPI
    │   └── exception/    RFC 7807 error handling
    ├── src/test/...      unit, web-layer and embedded-Kafka integration tests
    ├── requests.http     sample API calls
    └── Dockerfile
```

## Architecture at a glance

```mermaid
flowchart LR
    U([Customer]) --> GW[API Gateway]
    GW --> CS[Customer Service ✅]
    GW --> CA[Card Service]
    CS -- application-submitted --> K{{Kafka}}
    K --> CR[Credit Rating Service]
    CR -- score-updated --> K
    K --> CA
    CA -- application-decision --> K
    K -- score-updated / application-decision --> CS
```

**Customer Service** responsibilities
1. `POST /api/v1/applications` — validates basic, employment and identity info, saves the customer and the application, publishes `zbank.customer.application-submitted` → triggers the credit rating check.
2. Consumes `zbank.credit.score-updated` → **updates the customer credit score**, application → `CREDIT_CHECKED`.
3. Consumes `zbank.card.application-decision` → application → `APPROVED` (card type, limit, masked card number) / `REJECTED` / `ADDITIONAL_DOCUMENTS_REQUIRED`.
4. `GET /api/v1/applications/{id}`, `GET /api/v1/customers/{id}`, `GET /api/v1/customers/{id}/applications`.

## Run it

Prerequisites: JDK 17+, Docker.

```bash
cd credit-card-platform
docker compose up -d kafka kafka-ui
```

```bash
cd customer-service && ./mvnw spring-boot:run
```

Or everything in containers: `docker compose up -d --build`.

| URL | What |
|-----|------|
| http://localhost:8081/swagger-ui.html | Swagger UI |
| http://localhost:8081/h2-console | H2 console (JDBC URL `jdbc:h2:mem:customerdb`, user `sa`) |
| http://localhost:8081/actuator/health | Health |
| http://localhost:8090 | Kafka UI (topics and messages) |

## Demo script

1. Apply (or use `customer-service/requests.http`):

```bash
curl -s -X POST http://localhost:8081/api/v1/applications -H 'Content-Type: application/json' -d '{
  "personalDetails": {"firstName":"John","lastName":"Doe","dateOfBirth":"1990-05-20",
    "email":"john.doe@example.com","mobileNumber":"+919876543210","address":"221B Baker Street, London"},
  "employmentDetails": {"employmentType":"SALARIED","employerName":"HCL Technologies",
    "designation":"Senior Engineer","annualSalary":250000,"existingCreditCards":1},
  "identityDocument": {"documentType":"PASSPORT","documentNumber":"A1234567"}}'
```

   → `201 Created`, status `SUBMITTED`. Show the event on topic `zbank.customer.application-submitted` in Kafka UI.

2. Play the downstream services (score 500 → PLATINUM, 300 → GOLD, 150 → VISA, 50 → additional documents):

```bash
./scripts/simulate-downstream.sh <applicationId> <customerId> 500
```

3. Check the result: application `APPROVED`, `PLATINUM`, limit `40000`; customer `creditScore: 500`.

```bash
curl -s http://localhost:8081/api/v1/applications/<applicationId>
```

4. Show error handling: invalid fields → 400 with field list, under-18 → 422, apply again with the same passport → 409.

## Tests

```bash
cd customer-service && ./mvnw test
```

56 tests: domain rules, validators, service (Mockito), web layer (`@WebMvcTest`) and an end-to-end test with **embedded Kafka** (apply → event published → score consumed → decision consumed). JaCoCo report: `target/site/jacoco/index.html`.

## Key design points to talk about
* Database per service, event-driven choreography, Kafka key = applicationId for ordering.
* Publish to Kafka **after DB commit**; outbox pattern as the next step.
* Idempotent consumers via an explicit **state machine**; retry with back-off + **dead-letter topics**.
* Functional style: records, `Optional`, streams, business rules as a list of `Function`s, enums with behaviour.
* Validation in two layers: Bean Validation (format, 400) and business rules (422/409); RFC 7807 errors.
* Security: UUID ids, masked PII, no stack traces, non-root container; JWT at the gateway.
