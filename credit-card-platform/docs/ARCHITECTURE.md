# Z Bank Credit Card Platform — Microservice Architecture

Source: *HCL Hackathon Use Case — Credit Card Application*. Four user stories:

| # | User story | Owning service |
|---|------------|----------------|
| 1 | Apply for a new credit card (basic, employment, identity info) | **Customer Service** ✅ implemented |
| 2 | Customer credit rating (return bureau score or calculate it) | Credit Rating Service (designed) |
| 3 | Activate credit card (approve/reject, card number + first-time PIN) | Card Service (designed) |
| 4 | First-time login (change default PIN, audit "PIN GENERATED") | Card Service (designed) |

## 1. High-level view

```mermaid
flowchart LR
    Client([Customer / Web / Mobile]) --> GW[API Gateway<br/>JWT auth, rate limiting, routing]

    GW -->|POST /applications| CS[Customer Service<br/>:8081]
    GW -->|PUT /cards/pin| CARD[Card Service<br/>:8083]

    CS --- CSDB[(customer_db)]
    CR[Credit Rating Service<br/>:8082] --- CRDB[(rating_db)]
    CARD --- CARDDB[(card_db)]

    subgraph KAFKA [Apache Kafka]
        T1[[zbank.customer.application-submitted]]
        T2[[zbank.credit.score-updated]]
        T3[[zbank.card.application-decision]]
        T4[[zbank.card.audit]]
    end

    CS -- publish --> T1
    T1 -- consume --> CR
    T1 -- consume --> CARD
    CR -- publish --> T2
    T2 -- consume --> CS
    T2 -- consume --> CARD
    CARD -- publish --> T3
    T3 -- consume --> CS
    CARD -- publish --> T4
```

* **Database per service** — no service reads another service's tables; data is shared only through events.
* **Choreography** (no central orchestrator) — each service reacts to events and publishes its own.
* **Kafka key = applicationId** — every event of one application goes to the same partition, so it is processed in order.
* Infrastructure services that a production rollout would add: Config Server, Service Discovery (Eureka / Kubernetes DNS), centralised logging and tracing (Micrometer + OpenTelemetry), Schema Registry.

## 2. End-to-end flow

```mermaid
sequenceDiagram
    autonumber
    actor C as Customer
    participant CS as Customer Service
    participant K as Kafka
    participant CR as Credit Rating Service
    participant CA as Card Service

    C->>CS: POST /api/v1/applications
    CS->>CS: format + business validation, save (SUBMITTED)
    CS-->>C: 201 Created {applicationId, status: SUBMITTED}
    CS->>K: application-submitted (after DB commit)
    K->>CR: application-submitted
    CR->>CR: bureau score? else rules (cards>=2:300, >200k:500, 50k-200k:150, <50k:50)
    CR->>K: score-updated {creditScore}
    K->>CS: score-updated -> store score on customer, status CREDIT_CHECKED
    K->>CA: score-updated
    CA->>CA: 500 PLATINUM/40k, 300 GOLD/20k, 150 VISA/10k, 50 -> additional docs
    CA->>CA: generate card number + first-time PIN (hashed)
    CA->>K: application-decision {APPROVED, cardType, limit, maskedCardNumber}
    K->>CS: application-decision -> status APPROVED / ADDITIONAL_DOCUMENTS_REQUIRED
    C->>CS: GET /api/v1/applications/{id}
    C->>CA: PUT /api/v1/cards/pin {cardNumber, firstTimePin, documentId, newPin, confirmPin}
    CA->>K: card.audit {PIN GENERATED}
```

## 3. Kafka topics and event contracts

| Topic | Producer | Consumers | Payload |
|-------|----------|-----------|---------|
| `zbank.customer.application-submitted` | Customer | Credit Rating, Card | applicationId, customerId, customerName, employmentType, annualSalary, existingCreditCards, documentType, documentNumber |
| `zbank.credit.score-updated` | Credit Rating | Customer, Card | applicationId, customerId, creditScore, source (`BUREAU` / `CALCULATED`) |
| `zbank.card.application-decision` | Card | Customer | applicationId, decision (`APPROVED` / `REJECTED` / `ADDITIONAL_DOCUMENTS_REQUIRED`), cardType, creditLimit, maskedCardNumber, reason |
| `zbank.card.audit` | Card | Audit / Notification (future) | cardId, action (`PIN GENERATED`), timestamp |
| `<topic>.DLT` | Spring Kafka error handler | Operations | Records that failed after retries |

Every event carries an `eventId` and `occurredAt`. Payloads are plain JSON (no Java type headers), so services in any language can consume them.

## 4. Service responsibilities

### 4.1 Customer Service (implemented — `customer-service/`)
* `POST /api/v1/applications` — apply for a credit card.
* `GET /api/v1/applications/{id}` — track status, credit score and allocated card.
* `GET /api/v1/customers/{id}` and `/{id}/applications` — customer profile (document number masked) and history.
* Publishes `application-submitted`; consumes `score-updated` (acceptance criteria: *update the customer credit score*) and `application-decision`.

### 4.2 Credit Rating Service (design)
* Consumes `application-submitted`.
* Rule 1: if a bureau score exists for the identity document, return it as is.
* Rule 2: otherwise calculate — evaluated in this order:
  1. holds 2 or more credit cards → 300
  2. annual salary > 200,000 → 500
  3. 50,000 < salary ≤ 200,000 → 150
  4. salary ≤ 50,000 → 50
* Publishes `score-updated`.

### 4.3 Card Service (design)
* Consumes `score-updated` (+ caches `application-submitted` for the identity document).
* Allocation: 500 → PLATINUM 40,000; 300 → GOLD 20,000; 150 → VISA 10,000; 50 → request additional documents.
* Generates a Luhn-valid 16-digit card number and a random first-time PIN (`SecureRandom`), stores the PIN **BCrypt-hashed**.
* `PUT /api/v1/cards/pin` — validates card number, first-time PIN, document id, `newPin == confirmPin`, PIN not trivial; updates PIN and writes the first audit record `PIN GENERATED`.

## 5. Customer Service internals

```
controller  ->  service  ->  repository (JPA)
   |              |  \
  dto        validation  ApplicationEventPublisher --(AFTER_COMMIT)--> kafka/ApplicationEventRelay --> Kafka
                  ^
kafka/CustomerEventsConsumer <-- Kafka (score-updated, application-decision)
```

| Package | Contents |
|---------|----------|
| `controller` | REST endpoints, OpenAPI annotations |
| `dto` | Java records with Bean Validation (`@NotBlank`, `@Email`, `@Past`, `@Pattern`, `@Digits` …) |
| `validation` | `@ValidDocumentNumber` — document number format depends on document type |
| `service` | `CustomerApplicationService` (apply/query), `ApplicationEligibilityValidator` (business rules as a list of functions), `ApplicationStatusService` (event handlers) |
| `domain` | JPA entities `Customer`, `CreditCardApplication`; enums with behaviour (`ApplicationStatus` state machine, `DocumentType` format rules) |
| `kafka` | Transactional outbound relay and inbound listeners |
| `config` | Topics, retry + dead-letter error handler, Clock, OpenAPI |
| `exception` | Domain exceptions and `GlobalExceptionHandler` (RFC 7807 `ProblemDetail`) |

### Application state machine

```mermaid
stateDiagram-v2
    [*] --> SUBMITTED
    SUBMITTED --> CREDIT_CHECKED: score-updated
    SUBMITTED --> REJECTED
    CREDIT_CHECKED --> APPROVED: decision APPROVED
    CREDIT_CHECKED --> REJECTED: decision REJECTED
    CREDIT_CHECKED --> ADDITIONAL_DOCUMENTS_REQUIRED: score 50
    APPROVED --> [*]
    REJECTED --> [*]
    ADDITIONAL_DOCUMENTS_REQUIRED --> [*]
```

### Validations

| Type | Rule | HTTP |
|------|------|------|
| Mandatory / format | names (letters), DOB in past, email, mobile (10–14 digits), address length, salary ≥ 0 with 2 decimals, cards 0–25, document number per type (PASSPORT `A1234567`, PAN `ABCDE1234F`, NATIONAL_ID 12 digits, DRIVING_LICENSE `KA0120201234567`) | 400 `VALIDATION_FAILED` |
| Business | age 18–75; employer name required for SALARIED / SELF_EMPLOYED / BUSINESS_OWNER | 422 |
| Business | same identity document with different name/DOB | 422 `IDENTITY_MISMATCH` |
| Business | customer already has an active (submitted / in-progress / approved) application | 409 `DUPLICATE_APPLICATION` |
| Not found | unknown application / customer id | 404 |

### Reliability
* **Publish after commit** — `@TransactionalEventListener(AFTER_COMMIT)` sends to Kafka only if the DB transaction succeeds. Next step for guaranteed delivery: Transactional Outbox table + Debezium/poller.
* **Idempotent producer** (`enable.idempotence=true`, `acks=all`).
* **Idempotent consumers** — duplicates are detected via the state machine and ignored.
* **Out-of-order events** — a decision that arrives before the score fails the transition, is retried with exponential back-off, then lands on the DLT.
* **Poison messages** (bad JSON, invalid score, unknown application) go straight to `<topic>.DLT`.
* **Optimistic locking** (`@Version`) on both entities.

### Security
* Random UUID identifiers (not guessable sequential ids).
* Identity document number always masked in API responses (`****4567`); card number and PIN never stored in this service.
* No stack traces or internal messages in error responses; non-root Docker user.
* Authentication/authorisation (OAuth2/JWT) is enforced at the API Gateway; the service can be made a resource server with `spring-boot-starter-oauth2-resource-server`.
* Production: TLS + SASL on Kafka, encrypt PII columns, secrets from Vault / K8s secrets.

### Performance
* `open-in-view=false`, lazy associations with an `@EntityGraph` for the one query that needs the customer.
* Indexes on document (unique), email, customer id, status.
* Kafka partitions keyed by application id → horizontal scaling of consumers with per-application ordering.
* Stateless service → scale out behind the gateway; health/readiness probes via Actuator.
