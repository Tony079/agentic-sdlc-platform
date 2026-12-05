# Hackathon Build Plan: half day, 4 people, one Spring Boot app + H2

Design: [TDD-v0.2.md](TDD-v0.2.md) · Requirements: [PRD-v0.2.md](PRD-v0.2.md) · Contract: [API-Contract-v1.2.md](API-Contract-v1.2.md)

## 1. Scope cut

| Priority | Must be in the demo? | Items |
| --- | --- | --- |
| **P0** | Yes | All 8 contract endpoints + `/users/register` + `/users/token`. Schema-aligned H2 tables. Scoring and allocation rules with boundary tests. BCrypt PIN/CVV/password. Masked card number. JWT + owner/ADMIN checks. Validation + error envelope. `PIN GENERATED` / `PIN CHANGED` audit. One end-to-end journey test. Swagger UI. |
| **P1** | If P0 is green by 3:00 | 3-strike lockout. AES-GCM + HMAC for card and document numbers (P0 fallback: store the card number as-is plus `Last4`, and document that it would be encrypted). Credit bureau client + WireMock + circuit breaker. GitHub Actions CI. JaCoCo gate. Rate limit. ArchUnit. |
| **P2** | Nice to have | `DocImg` upload. Custom metrics. Postman collection polish. |

**Rule:** nobody starts P1 until the P0 journey test passes on `main`.

## 2. Who owns what

| Person | Packages | Endpoints | Key tests |
| --- | --- | --- | --- |
| **Dev 1** | `common`, `config`, `user` | `/users/register`, `/users/token` + security (JWT filter, `@PreAuthorize`, error handlers) | `UserServiceTest`, `JwtServiceTest`, `SecurityRulesTest` |
| **Dev 2** | `customer` (+ validation) | `POST/GET /customers`, (P2) document image | `CustomerControllerTest` (validation), `CustomerServiceTest`, validator tests |
| **Dev 3** | `creditscore`, `card` (allocation, generators) | credit-score POST/GET, `/cards/allocate/{id}`, `GET /customers/{id}/cards` | `CreditScoreCalculatorTest`, `CardTierPolicyTest`, `LuhnTest`, `CardAllocationServiceTest` |
| **Dev 4** | `auth` (PIN), `audit`, E2E + demo | `/auth/login`, `/cards/change-pin` | `PinPolicyTest`, `PinServiceTest`, `CreditCardJourneyIT`, Postman collection |

## 3. Timeline (4 hours)

| Time | Everyone / owner | Output |
| --- | --- | --- |
| 0:00–0:30 | **Dev 1** creates the project skeleton: Spring Initializr (Web, Validation, JPA, Security, Actuator, H2), `schema.sql` (TDD §3), `common` (ApiResponse, ErrorResponse, ErrorCode, exceptions, handler), and pushes it. **Others** write their failing rule tests and request/response records against the contract. | Skeleton on `main`, all four branches started |
| 0:30–2:30 | Each owner builds their package test-first (red → green → refactor). Dev 3 publishes `CustomerService` methods it needs early (agreed signatures: `getForUpdate(id)`, `saveScore(...)`, `setStatus(...)`). Small PRs merged every ~45 min. | All endpoints working in isolation |
| 2:30–3:00 | **Integration:** Dev 4 runs the journey test. Everyone fixes what it finds. | P0 green |
| 3:00–3:30 | P1 items (lockout → CI → encryption → bureau, in that order) | Extras |
| 3:30–4:00 | Freeze. README run steps, Swagger check, demo rehearsal (§4). | Demo ready |

**Interfaces agreed at 0:00** (so no one waits): `CustomerService.getForUpdate(long)`, `CustomerService.saveScore(Customer,int,ScoreSource)`, `CustomerService.setApplicationStatus(long,Status)`, `CustomerService.documentMatches(long, DocumentRef)`, `CardService.findByCardNumber(String)`, `AuditService.record(card, type, actor)`.

## 4. Demo script (5 minutes)

1. `mvn spring-boot:run -Dspring-boot.run.profiles=dev` → open Swagger UI.
2. Register → token → apply (Rahul, income 75,000, 1 card) → **201**.
3. Show a validation failure (age 17, bad mobile) → **400** with field errors in the envelope.
4. Credit score → **150, CALCULATED** → allocate → **201 VISA 10,000**, masked card number.
5. H2 console: `card_details.Pin`/`Cvv` are BCrypt hashes, `firstTimeLogin = true`; `audit_event` has `PIN_GENERATED`.
6. Read card number + PIN from `./data/delivered-cards.txt` (dev stub) → login → **CHANGE_PIN** → change PIN → **PIN_CHANGED**, card **ACTIVE**, audit row.
7. Second applicant with income 40,000 → score **50** → allocate → **ADDITIONAL_DOCUMENTS_REQUIRED**.
8. Wrong PIN 3 times → **423 CARD_LOCKED** (P1).
9. `mvn verify` → tests green + JaCoCo report (or the CI run on GitHub, P1).

## 5. Team conventions (code standards and reviews)

- **Style:** Java 17, records for DTOs, constructor injection only, no field `@Autowired`, no Lombok, `final` by default. Methods under ~25 lines. Stream/`Optional` pipelines for rules, plain loops where clearer.
- **Naming:** `*Controller`, `*Service`, `*Repository`, `*Request`/`*Response` records, `*Test` (unit), `*IT` (Spring context).
- **Layers:** controllers do no business logic. Only a package's own service touches its repositories. Throw `BusinessException` subclasses, never return null.
- **Security:** never log a request body, card number, CVV, PIN, password or document number. Use `Masking`.
- **Git:** branch per owner (`feat/user`, `feat/customer`, `feat/card`, `feat/auth`). Small PRs into `main`. Conventional commit messages (`feat:`, `test:`, `fix:`).
- **Review checklist** (one teammate approves each PR, max 5 min): tests added and green · validation + error code match the contract · no secrets/PII in logs · no cross-package repository use · names match the schema columns.
