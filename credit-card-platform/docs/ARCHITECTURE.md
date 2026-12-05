# Z Bank Credit Card Platform — Microservice Architecture

Source: *HCL Hackathon Use Case — Credit Card Application*. Four user stories:

| # | User story | Owning service |
|---|------------|----------------|
| 1 | Apply for a new credit card (basic, employment, identity info) | **Customer Service** ✅ implemented |
| 2 | Customer credit rating (return bureau score or calculate it) | Credit Rating Service (designed, not implemented) |
| 3 | Activate credit card (approve/reject, card number + first-time PIN) | Card Service (designed, not implemented) |
| 4 | First-time login (change default PIN, audit "PIN GENERATED") | Card Service (designed, not implemented) |

The Customer Service only **captures** the application. It publishes one event and consumes none: the credit score and the card decision live in the services that own them.

## 1. High-level view

```mermaid
flowchart LR
    Client([Customer / Web / Mobile]) --> GW[API Gateway<br/>JWT auth, rate limiting, routing]

    GW -->|POST /customers| CS[Customer Service<br/>:8081]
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
    T2 -- consume --> CARD
    CARD -- publish --> T3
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

    C->>CS: POST /api/v1/customers
    CS->>CS: format + business validation, save (SUBMITTED)
    CS-->>C: 201 Created {applicationId, status: SUBMITTED}
    CS->>K: application-submitted (after DB commit)
    K->>CR: application-submitted
    CR->>CR: bureau score? else rules (cards>=2:300, >200k:500, 50k-200k:150, <50k:50)
    CR->>K: score-updated {creditScore}
    K->>CA: score-updated
    CA->>CA: 500 PLATINUM/40k, 300 GOLD/20k, 150 VISA/10k, 50 -> additional docs
    CA->>CA: generate card number + first-time PIN (hashed)
    CA->>K: application-decision {APPROVED, cardType, limit, maskedCardNumber}
    C->>CA: GET /api/v1/cards/applications/{id} (status, card type, limit)
    C->>CA: PUT /api/v1/cards/pin {cardNumber, firstTimePin, documentId, newPin, confirmPin}
    CA->>K: card.audit {PIN GENERATED}
```

## 3. Kafka topics and event contracts

| Topic | Producer | Consumers | Payload |
|-------|----------|-----------|---------|
| `zbank.customer.application-submitted` | Customer | Credit Rating, Card | applicationId, customerId, customerName, employmentType, annualSalary, existingCreditCards, documentType, documentNumber |
| `zbank.credit.score-updated` | Credit Rating | Card | applicationId, customerId, creditScore, source (`BUREAU` / `CALCULATED`) |
| `zbank.card.application-decision` | Card | Notification (future) | applicationId, decision (`APPROVED` / `REJECTED` / `ADDITIONAL_DOCUMENTS_REQUIRED`), cardType, creditLimit, maskedCardNumber, reason |
| `zbank.card.audit` | Card | Audit / Notification (future) | cardId, action (`PIN GENERATED`), timestamp |
| `<topic>.DLT` | Consumers' Spring Kafka error handler | Operations | Records that failed after retries |

Every event carries an `eventId` and `occurredAt`. Payloads are plain JSON (no Java type headers), so services in any language can consume them.

## 4. Service responsibilities

### 4.1 Customer Service (implemented: `customer-service/`)
* `POST /api/v1/customers`: captures basic, address, employment and identity details, validates them, and creates the customer and the application (`SUBMITTED`) together.
* Publishes `application-submitted`, which starts the credit rating check.
* `GET /api/v1/customers/{customerId}`: returns all captured customer details (document number masked).
* `GET /api/v1/customers/applications/{applicationId}`: returns the submitted application.
* All endpoints are in one controller, `CustomerController`.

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
controller -> service -> repository (JPA, customer_db)
   |            |
  dto       validation + business rules
                |
     outbox/OutboxWriter  (same transaction: customer + address + application + outbox row)
                |
     outbox_events table --(every 1 s)--> outbox/OutboxPublisher --> Kafka --> mark SENT
```

| Package | Contents |
|---------|----------|
| `controller` | REST endpoints, OpenAPI annotations |
| `dto` | Java records with Bean Validation (`@NotBlank`, `@Email`, `@Past`, `@Pattern`, `@Digits` …) |
| `validation` | `@ValidDocumentNumber`: the document number format depends on the document type |
| `service` | `CustomerApplicationService` (apply + read), `ApplicationEligibilityValidator` (business rules as a list of functions) |
| `domain` | JPA entities `Customer` (with embedded `Employment` and `IdentityDocument`), `Address` (own table) and `CreditCardApplication` |
| `outbox` | `OutboxEvent` entity, `OutboxWriter` (stores the event in the business transaction), `OutboxPublisher` (scheduled send to Kafka + cleanup) |
| `config` | Topic creation, Clock, OpenAPI |
| `exception` | Domain exceptions and `GlobalExceptionHandler` (RFC 7807 `ProblemDetail`) |

### Validations

| Type | Rule | HTTP |
|------|------|------|
| Mandatory / format | names (letters), date of birth in the past, email, mobile (10–14 digits), structured address (line 1, city, state, postal code, country), salary ≥ 0 with 2 decimals, cards held 0–25, document number per type (PASSPORT `A1234567`, PAN `ABCDE1234F`, NATIONAL_ID 12 digits, DRIVING_LICENSE `KA0120201234567`) | 400 `VALIDATION_FAILED` |
| Business | age 18–75; employer name required for SALARIED / SELF_EMPLOYED / BUSINESS_OWNER | 422 |
| Business | identity document already registered to a different person | 422 `IDENTITY_MISMATCH` |
| Business | identity document already has an application | 409 `DUPLICATE_APPLICATION` |
| Not found | unknown application / customer id | 404 |

### Reliability
* **Transactional outbox** (solves the dual-write problem):
  * `OutboxWriter` saves the event in `outbox_events` in the **same transaction** as the customer, address and application (`Propagation.MANDATORY` enforces this). Either everything is committed or nothing is.
  * `OutboxPublisher` (`@Scheduled`, every 1 s) reads PENDING rows oldest first, sends each to Kafka, waits for the acknowledgement (`acks=all`) and marks it SENT.
  * If Kafka is down, rows stay PENDING (`attempts` and `last_error` are recorded) and are retried on the next run. A run stops at the first failure so later events never overtake earlier ones.
  * Delivery is **at-least-once**: a crash between Kafka's ack and the SENT update re-sends the event, so consumers de-duplicate on `eventId`.
  * A cleanup job deletes SENT rows older than 7 days.
  * Multiple instances: add `SELECT … FOR UPDATE SKIP LOCKED` or ShedLock so one row is published by one instance. At higher volume, Debezium (CDC on the outbox table) can replace polling.
* **Idempotent producer** (`enable.idempotence=true`, `acks=all`), message key = applicationId.
* **Optimistic locking** (`@Version`) on both entities; unique constraint on (document type, document number).

### Security
* Primary keys come from database sequences, so they are guessable (1, 2, 3 …). Authorisation must therefore check that the caller owns the customer/application id in the token (prevents IDOR); the Kafka `eventId` stays a UUID because it must be unique across services.
* The identity document number is always masked in API responses (`****4567`).
* No stack traces or internal messages in error responses; non-root Docker user.
* Authentication/authorisation (OAuth2/JWT) is enforced at the API Gateway; the service can become a resource server with `spring-boot-starter-oauth2-resource-server`.
* Production: TLS + SASL on Kafka, encrypt PII columns, secrets from Vault / Kubernetes secrets.

### Performance
* `open-in-view=false`, lazy association with an `@EntityGraph` where the customer is needed.
* Indexes on identity document (unique), email and customer id.
* Stateless service: scale out behind the gateway; health and readiness probes via Actuator.

### Data model (customer_db)

```mermaid
erDiagram
    customers ||--|| addresses : "lives at"
    customers ||--o{ credit_card_applications : submits
    credit_card_applications ||--o{ outbox_events : "message_key = application id"
    customers {
        bigint id PK "customer_seq"
        varchar first_name
        varchar last_name
        date date_of_birth
        varchar email
        varchar mobile_number
        varchar employment_type
        varchar employer_name
        varchar designation
        decimal annual_salary
        int existing_credit_cards
        varchar document_type "unique with document_number"
        varchar document_number
    }
    addresses {
        bigint id PK "address_seq"
        bigint customer_id FK "unique"
        varchar address_line1
        varchar address_line2
        varchar city
        varchar state
        varchar postal_code
        varchar country
    }
    credit_card_applications {
        bigint id PK "application_seq"
        bigint customer_id FK
        varchar status
        timestamp submitted_at
    }
    outbox_events {
        bigint id PK "outbox_seq"
        uuid event_id "unique"
        varchar event_type
        varchar topic
        varchar message_key
        varchar payload "JSON"
        varchar status "PENDING / SENT"
        int attempts
        varchar last_error
        timestamp created_at
        timestamp sent_at
    }
```
