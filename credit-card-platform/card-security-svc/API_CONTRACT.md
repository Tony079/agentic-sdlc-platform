# card-security-svc: API contract

**Use case:** First-time login (change the default PIN).
**Base URL:** `http://localhost:8084` · **Version:** `v1` · **Format:** JSON (UTF-8)
**OpenAPI:** `/v3/api-docs` · **Swagger UI:** `/swagger-ui.html`

## 1. Change the first-time PIN

`POST /api/v1/cards/pin/change`

### Request

```json
{
  "cardNumber": "4532011234567890",
  "firstTimePin": "4826",
  "documentNumber": "P1234567",
  "newPin": "7391",
  "confirmNewPin": "7391"
}
```

### Field rules (400 `VALIDATION_FAILED`)

| Field | Required | Rule |
|---|---|---|
| `cardNumber` | yes | exactly 16 digits **and** a valid Luhn checksum |
| `firstTimePin` | yes | exactly 4 digits |
| `documentNumber` | yes | the identity document number given when applying: `^[A-Za-z0-9-]{5,20}$`, matched case-insensitively |
| `newPin` | yes | exactly 4 digits |
| `confirmNewPin` | yes | must equal `newPin` (reported on `confirmNewPin`) |

### Business rules, in order

| # | Check | Result if it fails |
|---|---|---|
| 1 | The card exists | **401** `INVALID_CREDENTIALS`. Deliberately the same answer as a wrong PIN, so card numbers can't be probed. |
| 2 | The card is not locked | **423** `CARD_LOCKED` (audit `PIN_CHANGE_BLOCKED`) |
| 3 | The first-time PIN has not been changed already | **409** `PIN_ALREADY_CHANGED` |
| 4 | The first-time PIN (BCrypt) **and** the document number (peppered hash, constant-time compare) both match | **401** `INVALID_CREDENTIALS` with attempts remaining (audit `PIN_CHANGE_FAILED`). The **3rd** failure locks the card for 24 h and returns **423** `CARD_LOCKED` (audit `CARD_LOCKED`). |
| 5 | The new PIN differs from the first-time PIN and is not trivial (repeated digits, or ascending/descending runs such as `1234` or `4321`) | **422** `WEAK_PIN`. The first-time PIN stays usable. |

Failed attempts and audit rows are committed even when the request fails. A lock expires after `security.pin.lock-duration` (default 24h), after which the attempt counter resets.

### Response `200 OK`

```json
{
  "cardId": "8d1c0f7e-6a51-4f0a-9a3e-1f9f0c2b7d11",
  "maskedCardNumber": "XXXX-XXXX-XXXX-7890",
  "status": "PIN_GENERATED",
  "changedAt": "2026-12-05T09:30:12.441Z"
}
```

On success the service:
1. Stores the new PIN as a BCrypt hash and marks the first-time PIN as used.
2. Writes the **`PIN_GENERATED`** audit entry required by the acceptance criteria, including the client IP.
3. Publishes `card.pin.changed.v1`. card-issuance-svc then marks the card `ACTIVE`.

## 2. PIN audit trail (internal)

`GET /api/v1/cards/{cardId}/pin-audit` returns `200`, oldest first:

```json
[
  { "auditId": 1, "eventType": "FIRST_PIN_ISSUED", "reason": null, "clientIp": null, "createdAt": "2026-12-05T09:22:57.300Z" },
  { "auditId": 2, "eventType": "PIN_GENERATED", "reason": null, "clientIp": "10.0.0.1", "createdAt": "2026-12-05T09:30:12.441Z" }
]
```

`eventType` is one of `FIRST_PIN_ISSUED`, `PIN_GENERATED`, `PIN_CHANGE_FAILED`, `CARD_LOCKED`, `PIN_CHANGE_BLOCKED`.

## Errors (RFC 7807)

| HTTP | `errorCode` | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | Field rules above; `errors[]` lists each field |
| 400 | `MALFORMED_REQUEST` | Unreadable JSON / `cardId` not a UUID |
| 401 | `INVALID_CREDENTIALS` | Unknown card, wrong first-time PIN or wrong document number |
| 404 | `CARD_NOT_FOUND` | Audit trail requested for an unknown card |
| 409 | `PIN_ALREADY_CHANGED` | The first-time PIN was already replaced |
| 409 | `CONCURRENT_MODIFICATION` | Two changes raced on the same card; retry |
| 422 | `WEAK_PIN` | The new PIN equals the first-time PIN or is trivial |
| 423 | `CARD_LOCKED` | Too many failed attempts |
| 500 | `INTERNAL_ERROR` | Unexpected error |

Example:

```json
{
  "type": "about:blank", "title": "Unauthorized", "status": 401,
  "detail": "Card number, first-time PIN or document number is incorrect. Attempts remaining: 2",
  "instance": "/api/v1/cards/pin/change", "errorCode": "INVALID_CREDENTIALS",
  "correlationId": "7f61a750-4b0e-44e4-bb53-c40530fd26ef", "timestamp": "2026-12-05T09:22:56.651Z"
}
```

## Kafka contracts

All events use the same envelope:

```json
{ "eventId": "uuid", "eventType": "…", "version": 1, "occurredAt": "ISO-8601", "correlationId": "…", "payload": { } }
```

### Consumes `card.issued.v1` (key = `cardId`)

From card-issuance-svc:

```json
{
  "cardId": "uuid", "applicationId": "uuid", "customerId": "uuid",
  "cardNumberHash": "64 hex", "documentNumberHash": "64 hex",
  "firstTimePinHash": "$2a$10$…", "cardType": "PLATINUM", "maskedCardNumber": "XXXX-XXXX-XXXX-7890"
}
```

This creates the card's PIN record and the `FIRST_PIN_ISSUED` audit entry. It is idempotent per `eventId` and per `cardId`.

### Produces `card.pin.changed.v1` (key = `cardId`)

```json
{ "cardId": "uuid", "customerId": "uuid", "auditEvent": "PIN_GENERATED", "changedAt": "2026-12-05T09:30:12.441Z" }
```

`card.issued.v1.DLT` receives malformed events, and events that still fail after 3 retries.
