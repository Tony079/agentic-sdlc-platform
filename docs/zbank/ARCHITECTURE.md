# Z Bank Credit Card Platform: Microservice Architecture

Source: HCL Hackathon use case "Credit Card Application" (apply for a card, credit rating,
activate the card, first-time PIN change).

## 1. Services and responsibilities

| # | Service | Owns (database) | Responsibility | Status |
|---|---------|-----------------|----------------|--------|
| 1 | **customer-service** | `customer` (customer, employment, identity document) | Accepts a new credit-card application, validates it, stores the customer, publishes `CustomerCreated` | **Implemented** |
| 2 | **credit-rating-service** | `credit_score` | Consumes `CustomerCreated`. Returns the bureau score if one exists, otherwise computes it from the rules below. Publishes `CreditScoreUpdated` | Planned |
| 3 | **card-issuance-service** | `credit_card`, `card_application` | Consumes `CreditScoreUpdated`. Approves or rejects, picks the card type and limit, generates the card number and first-time PIN (stored hashed). Publishes `CardIssued` or `AdditionalDocumentsRequested` | Planned |
| 4 | **card-access-service** (first-time login) | `pin_audit` | Validates card number + first-time PIN + document id, sets the new PIN, writes audit `PIN_GENERATED`. Publishes `PinChanged` | Planned |
| 5 | **api-gateway** (Spring Cloud Gateway) | none | Single entry point, routing, TLS termination, rate limiting, auth | Planned |

Each service has its own database (database-per-service). Services do not read each other's
tables; they share data only through Kafka events or explicit APIs.

## 2. High-level view

```
                    +-------------+
 Client  ---HTTPS-->| api-gateway |
                    +------+------+
                           |
        +------------------+-------------------+------------------------+
        | POST /api/v1/customers               | POST /api/v1/cards/... | (status queries)
        v                                      v                        
+------------------+                  +--------------------+
| customer-service |                  | card-access-service|
+--------+---------+                  +----------+---------+
         | CustomerCreated                       ^  card + PIN hash
         v                                       |  (CardIssued event)
  [zbank.customer.created.v1]                    |
         |                                       |
         v                                       |
+-----------------------+  CreditScoreUpdated  +-----------------------+
| credit-rating-service |--------------------->| card-issuance-service |
+-----------------------+ [zbank.credit-score  +-----------------------+
                           .updated.v1]           | CardIssued / AdditionalDocumentsRequested
                                                  v
                                   [zbank.card.issued.v1]
                                   [zbank.card.documents-requested.v1]
```

## 3. Event flow (choreography)

1. Client calls `POST /api/v1/customers` with personal, employment and identity document data.
2. customer-service validates (format + business rules), saves the customer with status
   `APPLICATION_SUBMITTED`, and after commit publishes `CustomerCreated` to
   `zbank.customer.created.v1` (key = `customerId`, so all events for a customer stay ordered).
3. credit-rating-service consumes it and calculates the score:
   - bureau score available: return it as is;
   - otherwise, first matching rule: holds 2 or more cards: 300; annual salary > 200,000: 500;
     50,000 < salary < 200,000: 150; salary < 50,000: 50.
   It stores the score and publishes `CreditScoreUpdated`.
4. card-issuance-service applies the allocation rules: 500: PLATINUM, limit 40,000;
   300: GOLD, 20,000; 150: VISA, 10,000; 50: `AdditionalDocumentsRequested` (workflow out of scope).
   It generates a Luhn-valid card number and a random first-time PIN, stores the PIN hashed (BCrypt),
   and publishes `CardIssued` (never containing the PIN).
5. card-access-service: the customer submits card number, first-time PIN, document id, new PIN and
   confirmation. It verifies them, stores the new PIN hash and writes audit `PIN_GENERATED`.

Customer status is kept up to date by customer-service consuming the downstream events
(`CREDIT_CHECKED`, `CARD_ISSUED`, `DOCUMENTS_REQUESTED`).

## 4. Kafka topics

| Topic | Producer | Consumers | Key |
|-------|----------|-----------|-----|
| `zbank.customer.created.v1` | customer-service | credit-rating-service | customerId |
| `zbank.credit-score.updated.v1` | credit-rating-service | card-issuance-service, customer-service | customerId |
| `zbank.card.issued.v1` | card-issuance-service | card-access-service, customer-service | customerId |
| `zbank.card.documents-requested.v1` | card-issuance-service | customer-service | customerId |
| `*.DLT` | Spring Kafka `DeadLetterPublishingRecoverer` | ops | same |

Event envelope fields: `eventId` (UUID, used by consumers for idempotency), `eventType`,
`eventVersion`, `occurredAt`, then the payload. Topic names carry a version suffix so a breaking
change gets a new topic.

## 5. Cross-cutting decisions

- **Stack:** Java 21, Spring Boot 3.3, Spring Kafka, Spring Data JPA, Bean Validation. H2 for local
  development, PostgreSQL per service in deployed environments.
- **Reliability:** producers use `acks=all` and idempotence. customer-service publishes after the
  database commit (`@TransactionalEventListener(AFTER_COMMIT)`). Next step: a transactional outbox,
  so an event cannot be lost if Kafka is down at commit time.
- **Idempotent consumers:** each consumer records processed `eventId`s; retries with backoff, then DLT.
- **Errors:** RFC 7807 `ProblemDetail` responses; 400 validation, 409 duplicate, 500 generic
  (no internal details leaked).
- **Security:** identity document numbers are masked in responses, logs and events; PINs are only
  stored as BCrypt hashes and never published; gateway handles authentication (OAuth2/JWT).
- **Observability:** Spring Boot Actuator health/metrics; correlation id propagated as a Kafka header.
- **Testing:** unit tests (JUnit 5, Mockito), web-slice tests (`@WebMvcTest`), and Kafka integration
  tests with `@EmbeddedKafka`.
