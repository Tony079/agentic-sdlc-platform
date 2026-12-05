# API Contract: Z Bank Credit Card Application, v1.1

> **Superseded by [API-Contract-v1.2.md](API-Contract-v1.2.md).** Kept for history.

Base path: `/api/v1`. Media type: `application/json; charset=UTF-8`. Timestamps use ISO-8601 local date-time (`2026-12-05T11:30:00`). The machine-readable version is in [openapi.yaml](openapi.yaml). Requirement IDs (FR-*, D-*) refer to [PRD-v0.1.md](PRD-v0.1.md).

## 1. Endpoint summary

| # | Method | Path | Purpose | Success |
| --- | --- | --- | --- | --- |
| 1 | POST | `/customers` | Submit a credit card application | 201 |
| 2 | GET | `/customers/{customerId}` | Get the customer profile | 200 |
| 3 | POST | `/customers/{customerId}/credit-score` | Calculate (or return) and store the credit score | 200 |
| 4 | GET | `/customers/{customerId}/credit-score` | Read the stored credit score | 200 |
| 5 | POST | `/cards/allocate/{customerId}` | Approve and issue a card, or request documents | 201 / 200 |
| 6 | GET | `/customers/{customerId}/cards` | List the customer's cards | 200 |
| 7 | POST | `/auth/login` | First-time login check | 200 |
| 8 | PUT | `/cards/change-pin` | Change the default PIN | 200 |

## 2. Common envelopes

Success:

```json
{ "success": true, "message": "optional text", "data": { } }
```

Error (new in v1.1, D-08):

```json
{
  "success": false,
  "errorCode": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "errors": [
    { "field": "mobile", "rejectedValue": "12345", "message": "must be a 10-digit mobile number starting with 6-9" }
  ],
  "path": "/api/v1/customers",
  "timestamp": "2026-12-05T11:30:00",
  "traceId": "4bf92f3577b34da6"
}
```

`rejectedValue` is never filled in for PIN, card number or document number fields.

### Error codes

| HTTP | errorCode | When |
| --- | --- | --- |
| 400 | `VALIDATION_FAILED` | Mandatory, format or cross-field rule failed |
| 400 | `MALFORMED_REQUEST` | Unreadable JSON, wrong type, unknown enum value |
| 401 | `INVALID_CREDENTIALS` | Wrong card number, PIN or document (one message for all) |
| 404 | `CUSTOMER_NOT_FOUND` | Unknown customerId |
| 404 | `SCORE_NOT_AVAILABLE` | GET credit-score before scoring |
| 409 | `DUPLICATE_APPLICATION` | Identity document already registered |
| 409 | `SCORE_NOT_AVAILABLE` | Allocate before scoring |
| 409 | `CARD_ALREADY_ISSUED` | Allocate twice |
| 409 | `PIN_ALREADY_CHANGED` | First-time flow used after the PIN was changed |
| 409 | `CONCURRENT_UPDATE` | The same record was changed by a concurrent request. Retry. |
| 422 | `INVALID_CUSTOMER_DATA` | Stored data cannot be scored |
| 423 | `CARD_LOCKED` | Card blocked after 3 failed attempts |
| 500 | `INTERNAL_ERROR` | Unexpected error (generic message, traceId only) |

## 3. Endpoints

### 3.1 POST `/customers`: apply for a credit card

Request:

```json
{
  "firstName": "Rahul",
  "middleName": "Kumar",
  "lastName": "Sharma",
  "dateOfBirth": "1998-05-15T00:00:00",
  "gender": "M",
  "mobile": "9876543210",
  "emailAddress1": "rahul@example.com",
  "emailAddress2": "rahul.work@example.com",
  "empStatus": "ACTIVE",
  "empType": "SALARIED",
  "orgName": "ABC Technologies",
  "totalIncome": 75000.00,
  "noOfCards": 1,
  "address": {
    "addressLine1": "MG Road",
    "addressLine2": "Near City Mall",
    "adrsType": "PERMANENT",
    "city": "Hyderabad",
    "state": "Telangana",
    "country": "India",
    "pincode": 500081
  },
  "document": {
    "docType": "PASSPORT",
    "docNumber": "P1234567",
    "verificationStatus": "PENDING"
  }
}
```

Field rules: PRD §8.1 and §8.2. `emailAdress2` (original spelling) is still accepted as a deprecated alias. `document.verificationStatus` is ignored on input; the server always sets `PENDING`.

Response `201 Created` (`Location: /api/v1/customers/1001`):

```json
{
  "success": true,
  "message": "Customer application submitted successfully",
  "data": { "customerId": 1001, "applicationStatus": "SUBMITTED", "nextAction": "CREDIT_CHECK", "createdOn": "2026-12-05T11:30:00" }
}
```

Errors: 400 `VALIDATION_FAILED` / `MALFORMED_REQUEST`, 409 `DUPLICATE_APPLICATION`.

### 3.2 GET `/customers/{customerId}`

Response `200 OK`:

```json
{
  "success": true,
  "data": {
    "id": 1001,
    "firstName": "Rahul", "middleName": "Kumar", "lastName": "Sharma",
    "dateOfBirth": "1998-05-15T00:00:00", "gender": "M",
    "mobile": "9876543210",
    "emailAddress1": "rahul@example.com", "emailAddress2": "rahul.work@example.com",
    "empStatus": "ACTIVE", "empType": "SALARIED", "orgName": "ABC Technologies",
    "totalIncome": 75000.00, "cibilScore": 150, "noOfCards": 1,
    "applicationStatus": "SCORED",
    "address": { "id": 201, "addressLine1": "MG Road", "addressLine2": "Near City Mall", "adrsType": "PERMANENT",
                 "city": "Hyderabad", "state": "Telangana", "country": "India", "pincode": 500081 },
    "document": { "id": 301, "docType": "PASSPORT", "docNumber": "XXXX4567", "verificationStatus": "PENDING" }
  }
}
```

`cibilScore` is `null` until the customer is scored. `docNumber` is masked: only the last 4 characters are shown (NFR-02). Errors: 404 `CUSTOMER_NOT_FOUND`.

### 3.3 POST `/customers/{customerId}/credit-score`

No request body. Applies the rules in PRD §7.1 and stores the result. The call is idempotent.

Response `200 OK`:

```json
{ "success": true, "message": "Credit score calculated successfully",
  "data": { "customerId": 1001, "cibilScore": 150, "scoreSource": "CALCULATED" } }
```

`scoreSource` is `BUREAU` when a score already existed. Errors: 404 `CUSTOMER_NOT_FOUND`, 422 `INVALID_CUSTOMER_DATA`.

### 3.4 GET `/customers/{customerId}/credit-score`

Response `200 OK`:

```json
{ "success": true, "data": { "customerId": 1001, "cibilScore": 150, "scoreSource": "CALCULATED" } }
```

Errors: 404 `CUSTOMER_NOT_FOUND`, 404 `SCORE_NOT_AVAILABLE`.

### 3.5 POST `/cards/allocate/{customerId}`

No request body. Applies the rules in PRD §7.2.

Approved, `201 Created`:

```json
{
  "success": true,
  "message": "Credit card allocated successfully",
  "data": { "cardId": 501, "customerId": 1001, "cardType": "VISA", "maskedCardNumber": "XXXX-XXXX-XXXX-1234",
            "creditLimit": 10000, "expDate": "2029-12", "cardStatus": "ISSUED", "pinStatus": "PIN_GENERATED" }
}
```

Score below 150 (for example 50), `200 OK`:

```json
{ "success": true, "message": "Additional documents required",
  "data": { "customerId": 1001, "allocationStatus": "ADDITIONAL_DOCUMENTS_REQUIRED" } }
```

The full card number and the PIN are never returned (FR-CARD-05, FR-CARD-09). Errors: 404 `CUSTOMER_NOT_FOUND`, 409 `SCORE_NOT_AVAILABLE`, 409 `CARD_ALREADY_ISSUED`.

### 3.6 GET `/customers/{customerId}/cards`

Response `200 OK`:

```json
{ "success": true, "data": [
  { "id": 501, "maskedCardNumber": "XXXX-XXXX-XXXX-1234", "cardType": "VISA", "creditLimit": 10000,
    "cardStatus": "ISSUED", "pinStatus": "PIN_GENERATED",
    "expDate": "2029-12", "approvedDate": "2026-12-05T11:30:00", "approvedBy": "SYSTEM" } ] }
```

An empty array means the customer has no cards. Errors: 404 `CUSTOMER_NOT_FOUND`.

### 3.7 POST `/auth/login`: first-time login

Request (D-06: send `documentNumber`, or the internal `documentId` as in contract v1.0):

```json
{ "cardNumber": "4111111111111234", "firstTimePin": "482916", "documentNumber": "P1234567" }
```

```json
{ "cardNumber": "4111111111111234", "firstTimePin": "482916", "documentId": 301 }
```

Response `200 OK`:

```json
{ "success": true, "message": "First-time login verified",
  "data": { "customerId": 1001, "cardId": 501, "actionRequired": "CHANGE_PIN" } }
```

Errors: 400 `VALIDATION_FAILED`, 401 `INVALID_CREDENTIALS`, 409 `PIN_ALREADY_CHANGED`, 423 `CARD_LOCKED`.

### 3.8 PUT `/cards/change-pin`

Request:

```json
{ "cardNumber": "4111111111111234", "firstTimePin": "482916", "documentNumber": "P1234567",
  "newPin": "729314", "confirmNewPin": "729314" }
```

Response `200 OK`:

```json
{ "success": true, "message": "PIN changed successfully",
  "data": { "cardId": 501, "pinStatus": "PIN_CHANGED", "cardStatus": "ACTIVE" } }
```

Errors: 400 `VALIDATION_FAILED` (mismatch, same as the old PIN, trivial PIN), 401 `INVALID_CREDENTIALS`, 409 `PIN_ALREADY_CHANGED`, 423 `CARD_LOCKED`.

## 4. Changelog against the original contract (v1.0)

| # | Change | Reason |
| --- | --- | --- |
| 1 | Added base path `/api/v1` | Versioning |
| 2 | `emailAdress2` → `emailAddress2` (old name kept as a deprecated alias) | Typo (D-05) |
| 3 | Added the error envelope and error codes | Missing in v1.0 (D-08) |
| 4 | Added `applicationStatus`, `nextAction` to the POST /customers response | Shows the client the next step (FR-APP-06) |
| 5 | Added `scoreSource` to GET credit-score | Consistent with POST |
| 6 | Added `expDate` to the allocate response, and `creditLimit`, `cardStatus`, `pinStatus` to GET cards | The client needs the card state |
| 7 | Added `documentNumber` to login and change-pin. `documentId` is still accepted. | Slide wording (D-06) |
| 8 | `docNumber` masked in GET /customers | PII protection (NFR-02) |
| 9 | Added `cardStatus` to the change-pin response | The card becomes ACTIVE |
