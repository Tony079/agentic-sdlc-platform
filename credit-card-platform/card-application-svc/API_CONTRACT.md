# card-application-svc: API contract

**Use case:** Apply for a new credit card.
**Base URL:** `http://localhost:8081` · **Version:** `v1` · **Format:** JSON (UTF-8)
**OpenAPI:** `/v3/api-docs` · **Swagger UI:** `/swagger-ui.html`

## Common headers

| Header | Direction | Notes |
|---|---|---|
| `Content-Type: application/json` | request | Required on POST |
| `X-Correlation-Id` | request / response | Optional on request (1–64 chars `[A-Za-z0-9-]`); generated if missing. Echoed on every response, forwarded to credit-rating-svc and copied into Kafka events. |

## 1. Submit an application

`POST /api/v1/applications`

The service validates the input, rejects duplicates, saves the customer, employment and identity document, and **synchronously** asks `credit-rating-svc` for a credit score. It then saves the application as `SCORED` and queues an `ApplicationScored` event (transactional outbox). The card decision follows asynchronously; poll `GET /api/v1/applications/{id}`.

The whole operation runs in one transaction: if credit rating is unavailable, nothing is saved and the call can be retried.

### Request

```json
{
  "personal": {
    "firstName": "Jane",
    "lastName": "Doe",
    "dateOfBirth": "1990-04-15",
    "email": "jane.doe@example.com",
    "mobile": "+14155550123",
    "addressLine": "1 Main Street",
    "city": "Springfield",
    "country": "US"
  },
  "employment": {
    "employmentType": "SALARIED",
    "employerName": "Acme Corp",
    "annualSalary": 250000,
    "existingCardsCount": 1
  },
  "identityDocument": {
    "documentType": "PASSPORT",
    "documentNumber": "P1234567"
  }
}
```

### Field rules

| Field | Required | Rule |
|---|---|---|
| `personal.firstName`, `personal.lastName` | yes | ≤ 50 chars, letters, spaces, `'` and `-`, starting with a letter |
| `personal.dateOfBirth` | yes | ISO date `yyyy-MM-dd`; applicant must be **18–120** years old |
| `personal.email` | yes | valid email, ≤ 100 chars; stored lower-case; must be unique |
| `personal.mobile` | yes | `^\+?[0-9]{10,14}$` |
| `personal.addressLine` | yes | ≤ 200 chars |
| `personal.city` | yes | ≤ 50 chars |
| `personal.country` | yes | ISO 3166-1 alpha-2, upper case (e.g. `US`) |
| `employment.employmentType` | yes | `SALARIED`, `SELF_EMPLOYED`, `UNEMPLOYED`, `RETIRED`, `STUDENT` |
| `employment.employerName` | if `SALARIED` | ≤ 100 chars |
| `employment.annualSalary` | yes | ≥ 0, max 12 integer digits and 2 decimals (USD) |
| `employment.existingCardsCount` | yes | integer 0–50 |
| `identityDocument.documentType` | yes | `PASSPORT`, `DRIVING_LICENSE`, `NATIONAL_ID` |
| `identityDocument.documentNumber` | yes | `^[A-Za-z0-9-]{5,20}$`; matched case-insensitively; one application per document |

### Response `201 Created`

`Location: /api/v1/applications/{applicationId}`

```json
{
  "applicationId": "40d9b31f-d66c-483a-878f-d0729c6dc784",
  "customerId": "e6617208-272a-466c-ac6c-4aac397ae612",
  "status": "SCORED",
  "creditScore": 500,
  "createdAt": "2026-12-05T09:22:55.759Z",
  "updatedAt": "2026-12-05T09:22:56.014Z"
}
```

## 2. Get application status

`GET /api/v1/applications/{applicationId}`

### Response `200 OK`

Fields with no value are left out of the response.

```json
{
  "applicationId": "40d9b31f-d66c-483a-878f-d0729c6dc784",
  "customerId": "e6617208-272a-466c-ac6c-4aac397ae612",
  "status": "APPROVED",
  "creditScore": 500,
  "cardType": "PLATINUM",
  "creditLimit": 40000.00,
  "maskedCardNumber": "XXXX-XXXX-XXXX-4821",
  "createdAt": "2026-12-05T09:22:55.759Z",
  "updatedAt": "2026-12-05T09:22:57.102Z"
}
```

For `ADDITIONAL_DOCS_REQUIRED` or `REJECTED`, `decisionReason` is filled in and the card fields are absent.

### Status lifecycle

```
SUBMITTED ──(credit score received, same request)──► SCORED
SCORED ──(card.application.decided.v1)──► APPROVED | ADDITIONAL_DOCS_REQUIRED | REJECTED
```

## Errors (RFC 7807 `application/problem+json`)

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "One or more fields are invalid",
  "instance": "/api/v1/applications",
  "errorCode": "VALIDATION_FAILED",
  "correlationId": "6946dcad-6550-47af-b81f-b23969382945",
  "timestamp": "2026-12-05T09:22:56.169Z",
  "errors": [ { "field": "personal.email", "message": "email must be a valid address" } ]
}
```

| HTTP | `errorCode` | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | A field rule failed; `errors[]` lists each field |
| 400 | `MALFORMED_REQUEST` | Unreadable JSON, unknown enum value, or `applicationId` not a UUID |
| 404 | `APPLICATION_NOT_FOUND` | Unknown `applicationId` |
| 409 | `DUPLICATE_APPLICATION` | An application already exists for this identity document |
| 409 | `EMAIL_ALREADY_REGISTERED` | Email already used by another customer |
| 409 | `DATA_CONFLICT` / `CONCURRENT_MODIFICATION` | Race on a unique key / optimistic lock; retry |
| 502 | `CREDIT_RATING_REJECTED` | credit-rating-svc answered 4xx |
| 503 | `CREDIT_RATING_UNAVAILABLE` | credit-rating-svc down or timed out (connect 2 s, read 5 s); nothing was saved, retry |
| 500 | `INTERNAL_ERROR` | Unexpected error |

## Outbound REST dependency

`POST {CREDIT_RATING_BASE_URL}/api/v1/credit-scores/evaluate` (see the credit-rating-svc contract).
The service sends the peppered SHA-256 of the document number as `customerRef`, never the number itself.

## Kafka contracts

All events use the same JSON envelope; the message key is the aggregate id shown below.

```json
{
  "eventId": "uuid",
  "eventType": "ApplicationScored",
  "version": 1,
  "occurredAt": "2026-12-05T09:22:56.014Z",
  "correlationId": "demo-001",
  "payload": { }
}
```

### Produces `application.scored.v1` (key = `applicationId`)

Consumed by card-issuance-svc.

```json
{
  "applicationId": "40d9b31f-d66c-483a-878f-d0729c6dc784",
  "customerId": "e6617208-272a-466c-ac6c-4aac397ae612",
  "documentNumberHash": "9f2c…64 hex chars",
  "creditScore": 500,
  "scoreSource": "CALCULATED"
}
```

### Consumes `card.application.decided.v1` (key = `applicationId`)

Produced by card-issuance-svc. `decision` is one of `APPROVED`, `ADDITIONAL_DOCS_REQUIRED`, `REJECTED`.

```json
{
  "applicationId": "40d9b31f-d66c-483a-878f-d0729c6dc784",
  "decision": "APPROVED",
  "cardType": "PLATINUM",
  "creditLimit": 40000.00,
  "maskedCardNumber": "XXXX-XXXX-XXXX-4821",
  "reason": null
}
```

**Consumer guarantees:**
- Idempotent per `eventId` (`processed_event` table).
- A decision for an application that is already decided is ignored.
- Malformed events go straight to `card.application.decided.v1.DLT`. Other failures are retried 3 times (1 s, 2 s, 4 s) before going to the DLT.
