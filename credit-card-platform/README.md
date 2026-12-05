# Z Bank — Credit Card Platform: Customer Service

[![customer-service CI](https://github.com/Tony079/agentic-sdlc-platform/actions/workflows/customer-service-ci.yml/badge.svg?branch=claude/upbeat-clarke-5zj0c8)](https://github.com/Tony079/agentic-sdlc-platform/actions/workflows/customer-service-ci.yml)

Solution for the **HCL Hackathon use case "Credit Card Application"**, built with Java 17, Spring Boot 3 and Kafka.

This repository implements **only the Customer Service**: the *"Apply for a new credit card"* user story, where all the customer details are captured.
The overall microservice architecture (including the services that are not implemented here) is described in **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)**.

## What the Customer Service does

1. `POST /api/v1/customers` captures the customer details and creates **both the customer and the credit card application** in one transaction:
   * **Basic information**: first name, last name, date of birth, email, mobile number
   * **Address** (stored in its own `addresses` table): address line 1 and 2, city, state, postal code, country
   * **Employment information**: employment type, employer name, designation, annual salary, number of credit cards already held
   * **Identity document**: document type and document number
2. Validates the input (mandatory, format and business rules).
3. Saves the customer and the application (status `SUBMITTED`).
4. Stores a `zbank.customer.application-submitted` event in the `outbox_events` table **in the same transaction**; the outbox publisher then sends it to Kafka. This is the hand-off that lets the Credit Rating Service run the credit check (acceptance criterion: *"On providing valid information, do check for user credit rating"*).

Read endpoints:
* `GET /api/v1/customers/{customerId}`: all captured customer details (personal, address, employment, identity with the document number masked)
* `GET /api/v1/customers/applications/{applicationId}`: the submitted application

All endpoints are in a single controller, `CustomerController`.

```mermaid
sequenceDiagram
    actor C as Customer
    participant CS as Customer Service
    participant DB as customer_db (H2)
    participant K as Kafka
    C->>CS: POST /api/v1/customers
    CS->>CS: validate (400 / 422 / 409)
    CS->>DB: one transaction: customer + address + application (SUBMITTED) + outbox row (PENDING)
    CS-->>C: 201 Created {applicationId, customerId, status}
    loop every 1 second (OutboxPublisher)
        CS->>DB: read PENDING outbox rows (oldest first)
        CS->>K: zbank.customer.application-submitted
        K-->>CS: ack
        CS->>DB: mark row SENT
    end
    Note over K: consumed by Credit Rating Service (not in this repo)
```

## Project layout

```
credit-card-platform/
├── docs/ARCHITECTURE.md          # overall microservice architecture
├── docker-compose.yml            # Kafka (KRaft) + Kafka UI + customer-service
└── customer-service/
    ├── src/main/java/com/zbank/customer/
    │   ├── controller/   CustomerController (REST API)
    │   ├── dto/          request/response records + Bean Validation
    │   ├── validation/   custom @ValidDocumentNumber
    │   ├── service/      apply use case + business rules
    │   ├── domain/       JPA entities (Customer, Address, CreditCardApplication)
    │   ├── repository/   Spring Data JPA
    │   ├── mapper/       DTO <-> entity <-> event mapping
    │   ├── event/        ApplicationSubmittedEvent
    │   ├── outbox/       transactional outbox: entity, writer, scheduled Kafka publisher
    │   ├── config/       topic, Clock, OpenAPI
    │   └── exception/    RFC 7807 error handling
    ├── src/test/...      unit, web-layer and embedded-Kafka integration tests
    ├── requests.http     sample API calls
    └── Dockerfile
```

## Validations

| Type | Rule | HTTP |
|------|------|------|
| Mandatory / format | names (letters only), date of birth in the past, valid email, mobile 10–14 digits, address line 1 / city / state / postal code / country required (city, state, country letters only; postal code 3–10 characters), salary ≥ 0 with at most 2 decimals, cards held 0–25 | 400 `VALIDATION_FAILED` |
| Format | document number must match its type: PASSPORT `A1234567`, PAN `ABCDE1234F`, NATIONAL_ID 12 digits, DRIVING_LICENSE `KA0120201234567` | 400 |
| Business | age 18–75 | 422 `APPLICANT_UNDERAGE` / `APPLICANT_OVERAGE` |
| Business | employer name required for SALARIED / SELF_EMPLOYED / BUSINESS_OWNER | 422 `EMPLOYER_REQUIRED` |
| Business | identity document already registered to a different person | 422 `IDENTITY_MISMATCH` |
| Business | identity document already has an application | 409 `DUPLICATE_APPLICATION` |
| Lookup | unknown application / customer id | 404 `NOT_FOUND` |

## Run it

Prerequisites: JDK 17+, Docker Desktop running.

```bash
cd credit-card-platform
docker compose up -d kafka kafka-ui
```

Then run `CustomerServiceApplication` from IntelliJ, or:

```bash
cd customer-service && ./mvnw spring-boot:run
```

Or run everything in containers: `docker compose up -d --build`.

| URL | What |
|-----|------|
| http://localhost:8081/swagger-ui.html | Swagger UI |
| http://localhost:8081/h2-console | H2 console (JDBC URL `jdbc:h2:mem:customerdb`, user `sa`, no password) |
| http://localhost:8081/actuator/health | Health |
| http://localhost:8090 | Kafka UI: see the `zbank.customer.application-submitted` messages |

## Demo

1. Submit an application (or use `customer-service/requests.http` / Swagger):

```bash
curl -s -X POST http://localhost:8081/api/v1/customers -H 'Content-Type: application/json' -d '{
  "personalDetails": {"firstName":"John","lastName":"Doe","dateOfBirth":"1990-05-20",
    "email":"john.doe@example.com","mobileNumber":"+919876543210",
    "address":{"addressLine1":"221B Baker Street","addressLine2":"Marylebone","city":"London",
      "state":"Greater London","postalCode":"NW1 6XE","country":"United Kingdom"}},
  "employmentDetails": {"employmentType":"SALARIED","employerName":"HCL Technologies",
    "designation":"Senior Engineer","annualSalary":250000,"existingCreditCards":1},
  "identityDocument": {"documentType":"PASSPORT","documentNumber":"A1234567"}}'
```

   → `201 Created` with `applicationId`, `customerId`, status `SUBMITTED`.

2. Get the customer details: `GET http://localhost:8081/api/v1/customers/<customerId>` (document number masked as `****4567`).
3. Get the application: `GET http://localhost:8081/api/v1/customers/applications/<applicationId>`. The stored rows are also visible in the H2 console: `SELECT * FROM customers; SELECT * FROM addresses; SELECT * FROM outbox_events;` (status `SENT` once Kafka acknowledged the event).
4. Show the event in Kafka UI on topic `zbank.customer.application-submitted`.
5. Show error handling: invalid fields → 400 with a field list; under 18 → 422; same passport again → 409.

## Tests

```bash
cd customer-service && ./mvnw test
```

36 tests: document format rules, validators, service (Mockito), web layer (`@WebMvcTest`) and an end-to-end test with **embedded Kafka** (apply → details stored → event published). JaCoCo coverage report: `target/site/jacoco/index.html`.

## Continuous integration

GitHub Actions workflow: [`.github/workflows/customer-service-ci.yml`](../.github/workflows/customer-service-ci.yml). It runs on every push and pull request that touches `customer-service/`:

1. **Build, test and coverage**: JDK 17 (Temurin, Maven cache) → `./mvnw -B -ntp verify` (all 45 tests, including the embedded-Kafka integration test) → coverage table in the run summary → test and JaCoCo reports uploaded as artifacts.
2. **Build Docker image**: runs only if the tests pass and checks that the `Dockerfile` still builds (the image is not pushed).

## Design points
* Database per service; the Customer Service owns customer data and shares it only through a Kafka event.
* **Transactional outbox**: the event is saved in `outbox_events` in the same transaction as the customer and application, so data and event can never get out of sync (no "dual write"). `OutboxPublisher` sends PENDING rows to Kafka every second, marks them SENT after Kafka's acknowledgement, and retries if Kafka is down. Delivery is at-least-once; consumers de-duplicate on `eventId`. A cleanup job deletes SENT rows after 7 days.
* Kafka message key = applicationId, so all events for one application stay in order on one partition. Idempotent producer (`acks=all`).
* Functional style: records, `Optional`, streams, business rules as a list of `Function`s, enums with behaviour.
* Two validation layers: Bean Validation for format (400) and business rules (422/409); errors use RFC 7807 `ProblemDetail`.
* Ids are generated from database sequences (`customer_seq`, `address_seq`, `application_seq`, allocation size 50 so Hibernate can batch inserts).
* Security: identity document number masked in responses (`****4567`), no stack traces in errors, non-root container. Authentication (JWT) is done at the API gateway; because sequence ids are guessable, a customer must only be allowed to read their own data (ownership check against the token).
