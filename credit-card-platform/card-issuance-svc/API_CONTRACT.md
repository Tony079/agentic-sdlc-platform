# card-issuance-svc: API contract

**Use case:** Activate credit card (approve or reject the application, generate the card number and first-time PIN).
**Base URL:** `http://localhost:8083` · **Version:** `v1` · **Format:** JSON (UTF-8)
**OpenAPI:** `/v3/api-docs` · **Swagger UI:** `/swagger-ui.html`

The service is event-driven: decisions are made when `application.scored.v1` arrives. Its REST endpoints are read-only and internal.

## Card allocation rules (score bands)

Rules are stored in the `card_product` table. The highest band whose `minScore` is less than or equal to the score wins.

| Score | Decision | Card type | Limit (USD) |
|---|---|---|---|
| ≥ 500 | `APPROVED` | `PLATINUM` | 40,000 |
| 300–499 | `APPROVED` | `GOLD` | 20,000 |
| 150–299 | `APPROVED` | `VISA` | 10,000 |
| 0–149 | `ADDITIONAL_DOCS_REQUIRED` | none | none |
| < 0 | `REJECTED` | none | none |

The use case's exact scores (500, 300, 150, 50) fall into the matching bands. Bureau scores such as 720 are also covered.

When an application is **approved**, the service:
- Generates a **16-digit card number**: a 6-digit prefix by type, 9 random digits (`SecureRandom`) and a Luhn check digit. It is unique, stored AES-GCM encrypted plus a peppered SHA-256, and shown only masked (`XXXX-XXXX-XXXX-1234`).
- Generates a **4-digit first-time PIN** (`SecureRandom`, never trivial such as 1111 or 1234). Only its BCrypt hash leaves this service.
- Sets the card's expiry to the end of the month, 5 years ahead. Status starts as `ISSUED` and becomes `ACTIVE` when the customer changes the first-time PIN.

Delivering the card and PIN to the customer is out of scope. For local demos only, setting `DEMO_LOG_CREDENTIALS=true` writes the generated number and PIN to the log.

## REST endpoints

### `GET /api/v1/cards/{cardId}`
### `GET /api/v1/cards/by-application/{applicationId}`

Both return `200`:

```json
{
  "cardId": "8d1c0f7e-6a51-4f0a-9a3e-1f9f0c2b7d11",
  "applicationId": "40d9b31f-d66c-483a-878f-d0729c6dc784",
  "customerId": "e6617208-272a-466c-ac6c-4aac397ae612",
  "maskedCardNumber": "XXXX-XXXX-XXXX-4821",
  "cardType": "PLATINUM",
  "creditLimit": 40000.00,
  "expiryDate": "2031-12-31",
  "status": "ISSUED",
  "issuedAt": "2026-12-05T09:22:57.090Z",
  "activatedAt": null
}
```

`status` is one of `ISSUED`, `ACTIVE`, `BLOCKED`.

### `GET /api/v1/card-products`

Returns `200` with the allocation bands, highest first:

```json
[
  { "minScore": 500, "cardType": "PLATINUM", "creditLimit": 40000.00, "decision": "APPROVED" },
  { "minScore": 300, "cardType": "GOLD", "creditLimit": 20000.00, "decision": "APPROVED" },
  { "minScore": 150, "cardType": "VISA", "creditLimit": 10000.00, "decision": "APPROVED" },
  { "minScore": 0, "cardType": null, "creditLimit": null, "decision": "ADDITIONAL_DOCS_REQUIRED" }
]
```

### Errors (RFC 7807)

| HTTP | `errorCode` | When |
|---|---|---|
| 400 | `MALFORMED_REQUEST` | Id is not a UUID |
| 404 | `CARD_NOT_FOUND` | Unknown card, or no card for the application |
| 500 | `INTERNAL_ERROR` | Unexpected error |

## Kafka contracts

All events use the same envelope:

```json
{ "eventId": "uuid", "eventType": "…", "version": 1, "occurredAt": "ISO-8601", "correlationId": "…", "payload": { } }
```

### Consumes `application.scored.v1` (key = `applicationId`)

From card-application-svc:

```json
{ "applicationId": "uuid", "customerId": "uuid", "documentNumberHash": "64 hex", "creditScore": 500, "scoreSource": "CALCULATED" }
```

The application id is the primary key of `application_decision`, so each application is decided once, even if events are redelivered.

### Produces `card.application.decided.v1` (key = `applicationId`)

For card-application-svc:

```json
{ "applicationId": "uuid", "decision": "APPROVED", "cardType": "PLATINUM", "creditLimit": 40000.00,
  "maskedCardNumber": "XXXX-XXXX-XXXX-4821", "reason": null }
```

For `ADDITIONAL_DOCS_REQUIRED`, the card fields are `null` and `reason` is, for example, `"Credit score 50 is below 150: additional documents required"`.

### Produces `card.issued.v1` (key = `cardId`)

For card-security-svc. Only on approval, and carrying **hashes only**:

```json
{
  "cardId": "uuid", "applicationId": "uuid", "customerId": "uuid",
  "cardNumberHash": "64 hex", "documentNumberHash": "64 hex",
  "firstTimePinHash": "$2a$10$…", "cardType": "PLATINUM", "maskedCardNumber": "XXXX-XXXX-XXXX-4821"
}
```

### Consumes `card.pin.changed.v1` (key = `cardId`)

From card-security-svc. Marks the card `ACTIVE`:

```json
{ "cardId": "uuid", "customerId": "uuid", "auditEvent": "PIN_GENERATED", "changedAt": "ISO-8601" }
```

**Consumer guarantees:**
- Idempotent per `eventId`.
- Malformed events go to `<topic>.DLT` immediately.
- Other failures are retried 3 times with exponential backoff, then sent to `<topic>.DLT`.

**Producer guarantees:**
- Transactional outbox: the event is written in the same database transaction as the decision or card.
- The publisher uses `acks=all` and idempotent producers.
