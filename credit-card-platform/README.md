# Z Bank credit card platform: HCL Hackathon use case

Four Spring Boot 3.5 / Java 17 microservices. Each has its own PostgreSQL database, and they talk to each other through Kafka using a transactional outbox.

| Service | Port | User story | API contract |
|---|---|---|---|
| [card-application-svc](card-application-svc) | 8081 | Apply for a new credit card | [contract](card-application-svc/API_CONTRACT.md) |
| [credit-rating-svc](credit-rating-svc) | 8082 | Customer credit rating | [contract](credit-rating-svc/API_CONTRACT.md) |
| [card-issuance-svc](card-issuance-svc) | 8083 | Activate credit card (approve or reject, card number, first-time PIN) | [contract](card-issuance-svc/API_CONTRACT.md) |
| [card-security-svc](card-security-svc) | 8084 | First-time login (change default PIN) | [contract](card-security-svc/API_CONTRACT.md) |

Each service builds on its own and is shipped as a separate zip in [`dist/`](dist).

## Flow

```
Client ─POST /applications─► [card-application] ──REST (sync)──► [credit-rating]
                                   │  ▲                               (score: on file, or calculated + saved)
              application.scored.v1│  │card.application.decided.v1
                                   ▼  │
                             [card-issuance]  ── allocate by score band, generate card no. + first-time PIN
                                   │  ▲
                     card.issued.v1│  │card.pin.changed.v1  (card ISSUED → ACTIVE)
                                   ▼  │
Client ─POST /cards/pin/change─► [card-security]  ── verify PIN + document, save new PIN, audit PIN_GENERATED
```

## Kafka topics

| Topic | Key | Producer → Consumer |
|---|---|---|
| `application.scored.v1` | applicationId | card-application → card-issuance |
| `card.application.decided.v1` | applicationId | card-issuance → card-application |
| `card.issued.v1` | cardId | card-issuance → card-security |
| `card.pin.changed.v1` | cardId | card-security → card-issuance |
| `<topic>.DLT` | same | Dead-letter topic for each consumed topic (3 retries with exponential backoff first) |

All topics have 6 partitions. All events share one envelope: `eventId`, `eventType`, `version`, `occurredAt`, `correlationId`, `payload`.

**Guarantees:**
- **Producers:** the outbox row is written in the same transaction as the business change, then published with `acks=all` and an idempotent producer.
- **Consumers:** idempotent per `eventId` (`processed_event` table).
- **Sensitive data:** card numbers, document numbers and PINs never appear in clear in events or logs. Only peppered SHA-256 or BCrypt hashes are sent.

## Decisions on the open questions

1. **Rule precedence:** credit rules are checked in the order the use case lists them, so *2 or more cards → 300* wins over salary.
2. **Salary boundaries:** `> 200,000 → 500`; `50,000–200,000 inclusive → 150`; `< 50,000 → 50`.
3. **Scores that are not exactly 500/300/150/50** (bureau scores): allocated by band. `≥500` PLATINUM 40k, `≥300` GOLD 20k, `≥150` VISA 10k, below that additional documents required. The bands are data in `card_product`.
4. **Sync vs async:** card-application calls credit-rating synchronously, so the apply response already contains the score. Everything from issuance onward is asynchronous through Kafka.

**Other design choices:**
- On first-time login, an **unknown card returns the same 401** as a wrong PIN, so card numbers can't be probed. The **3rd failure locks** the card for 24 h.
- A card is `ISSUED` when generated and becomes `ACTIVE` once the first-time PIN is changed, via `card.pin.changed.v1`.
- There is one application per identity document, and each email belongs to one customer.

## Run the whole platform

```bash
for s in */pom.xml; do (cd "$(dirname "$s")" && mvn -q package -DskipTests); done
```

```bash
docker compose up --build
```

Try it:

```bash
curl -s -X POST localhost:8081/api/v1/applications -H 'Content-Type: application/json' -d '{
  "personal": {"firstName":"Jane","lastName":"Doe","dateOfBirth":"1990-04-15","email":"jane.doe@example.com",
               "mobile":"+14155550123","addressLine":"1 Main Street","city":"Springfield","country":"US"},
  "employment": {"employmentType":"SALARIED","employerName":"Acme Corp","annualSalary":250000,"existingCardsCount":1},
  "identityDocument": {"documentType":"PASSPORT","documentNumber":"P1234567"}}'
```

Poll the status (`APPROVED`, PLATINUM, 40,000) with the `applicationId` from the response:

```bash
curl -s localhost:8081/api/v1/applications/<applicationId>
```

The compose file sets `DEMO_LOG_CREDENTIALS=true` for card-issuance, so the generated card number and first-time PIN are in its log:

```bash
docker compose logs card-issuance-svc | grep "DEMO ONLY"
```

Change the PIN with them:

```bash
curl -s -X POST localhost:8084/api/v1/cards/pin/change -H 'Content-Type: application/json' -d '{
  "cardNumber":"<from log>","firstTimePin":"<from log>","documentNumber":"P1234567","newPin":"7391","confirmNewPin":"7391"}'
```

Kafka UI is at http://localhost:8090.

## Quality

- Bean Validation on every input, including custom `@Adult`, `@PinsMatch` and Luhn checks. Business validations return RFC 7807 problems with stable `errorCode` values and a `correlationId`.
- Functional style throughout: rule engines are `Predicate` enums and `Function`s over streams, DTOs and events are records, lookups use `Optional`.
- Tests per service: 19 in credit-rating, 18 in card-application, 33 in card-issuance, 24 in card-security, 94 in total.
  - Parameterised boundary tests for the score and allocation rules.
  - `@WebMvcTest` validation tests.
  - `@SpringBootTest` tests that run the services and Kafka listeners against H2.
- Security:
  - AES-GCM encryption at rest for card and document numbers, with peppered SHA-256 for lookups.
  - BCrypt for PINs, and constant-time comparison of the document hash.
  - Lockout after failed attempts, a full audit trail, and masked card numbers in every response.
  - Not included: authentication (JWT) and rate limiting, which would sit in an API gateway in front of these services.
