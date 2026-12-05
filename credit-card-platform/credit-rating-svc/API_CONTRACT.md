# credit-rating-svc: API contract

**Use case:** Customer credit rating.
**Base URL:** `http://localhost:8082` · **Version:** `v1` · **Format:** JSON (UTF-8)
**OpenAPI:** `/v3/api-docs` · **Swagger UI:** `/swagger-ui.html`

This is an internal service, called synchronously by card-application-svc. It does not use Kafka.

## Customer reference

Customers are identified by `customerRef`: the peppered SHA-256 of the upper-cased identity document number, as 64 lowercase hex characters. The raw document number never reaches this service.

## Credit check rules

1. **A score is on file:** return it as is (`ruleApplied = EXISTING_SCORE`).
2. **No score on file:** calculate it with the first matching rule below, save it as the customer's score (`source = CALCULATED`) and return it.

| Order | `ruleApplied` | Condition | Score |
|---|---|---|---|
| 1 | `CARDS_GTE_2` | `existingCardsCount >= 2` (checked first, wins over salary) | 300 |
| 2 | `SALARY_GT_200K` | `annualSalary > 200,000` | 500 |
| 3 | `SALARY_50K_TO_200K` | `50,000 <= annualSalary <= 200,000` | 150 |
| 4 | `SALARY_LT_50K` | `annualSalary < 50,000` | 50 |

Every evaluation is appended to the score history.

## 1. Evaluate a score

`POST /api/v1/credit-scores/evaluate`

### Request

```json
{
  "applicationId": "40d9b31f-d66c-483a-878f-d0729c6dc784",
  "customerId": "e6617208-272a-466c-ac6c-4aac397ae612",
  "customerRef": "9f2c4e…(64 hex)",
  "annualSalary": 250000,
  "existingCardsCount": 1
}
```

| Field | Required | Rule |
|---|---|---|
| `applicationId`, `customerId` | yes | UUID |
| `customerRef` | yes | `^[a-f0-9]{64}$` |
| `annualSalary` | yes | ≥ 0, max 12 integer digits and 2 decimals |
| `existingCardsCount` | yes | integer 0–50 |

### Response `200 OK`

```json
{
  "customerRef": "9f2c4e…",
  "score": 500,
  "source": "CALCULATED",
  "ruleApplied": "SALARY_GT_200K",
  "evaluatedAt": "2026-12-05T09:22:56.001Z"
}
```

`source` is `EXISTING` (bureau score loaded with PUT) or `CALCULATED`.

## 2. Get the score on file

`GET /api/v1/credit-scores/{customerRef}` returns `200`:

```json
{ "customerRef": "9f2c4e…", "score": 500, "source": "CALCULATED", "updatedAt": "2026-12-05T09:22:56.001Z" }
```

## 3. Score history

`GET /api/v1/credit-scores/{customerRef}/history` returns `200`, newest first:

```json
[ { "applicationId": "40d9b31f-…", "score": 500, "ruleApplied": "SALARY_GT_200K", "evaluatedAt": "2026-12-05T09:22:56.001Z" } ]
```

## 4. Record a known (bureau) score

`PUT /api/v1/credit-scores/{customerRef}`

```json
{ "score": 720, "customerId": "e6617208-272a-466c-ac6c-4aac397ae612" }
```

| Field | Required | Rule |
|---|---|---|
| `score` | yes | integer 1–900 |
| `customerId` | no | UUID |

Returns `200` with the same body as GET. Later evaluations for this customer return 720 as is (`ruleApplied = EXISTING_SCORE`). card-issuance-svc then allocates by score band, so 720 gives PLATINUM.

## Errors (RFC 7807)

Errors use the same shape as the other services: `errorCode`, `correlationId`, `timestamp`, plus `errors[]` for validation failures.

| HTTP | `errorCode` | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | Body field or `customerRef` path value is invalid |
| 400 | `MALFORMED_REQUEST` | Unreadable JSON |
| 404 | `CREDIT_SCORE_NOT_FOUND` | No score on file (GET only) |
| 409 | `DATA_CONFLICT` / `CONCURRENT_MODIFICATION` | Concurrent first evaluation for the same customer; retry |
| 500 | `INTERNAL_ERROR` | Unexpected error |
