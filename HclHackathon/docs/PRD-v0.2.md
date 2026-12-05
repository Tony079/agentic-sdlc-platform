# Product Requirements Document: Z Bank Credit Card Application

**Product:** Z Bank Credit Card Application (HCL Hackathon use case) **Version:** 0.2 (supersedes [v0.1](PRD-v0.1.md)) **Status:** Draft for review. No implementation has started.

**What changed in 0.2:** aligned with the *Customer Master Data Schema*: user accounts with roles (`Users` table), `Cvv`, `DocImg`, `firstTimeLogin`, exact table and column names. Still **one Spring Boot application with an H2 database** (no microservices). An optional credit bureau client shows **third-party integration** (P1). Full list in §14.

Labels: **[Fact]** stated in the source inputs. **[Assumption]** believed, not confirmed. **[Decision]** the default this design uses. **[Open]** needs confirmation.

Source inputs: *HCL Hackathon Use Case Slides* (2 pages), *API Contract for Customer Application* (8 endpoints), *Customer Master Data Schema* (Customer, Address, Document, CardDetails, Users, and an endpoint→table map), and the role's *Key Responsibilities*. The contract is in [API-Contract-v1.2.md](API-Contract-v1.2.md), and the design is in [TDD-v0.2.md](TDD-v0.2.md).

---

## 1. Executive summary

A new customer applies to Z Bank for a credit card. The system takes in the application, works out a credit score, approves the application and issues a card (or asks for more documents), and creates a card number and a first-time PIN. The customer then logs in for the first time and replaces the default PIN with their own. Every step is checked against mandatory, format and business rules, and the PIN events are audited.

## 2. Problem statement

Z Bank needs one simple, secure and testable service that takes a customer from application to an active card with a customer-chosen PIN. The rules for scoring and allocation must be deterministic and auditable, and sensitive data (card number, PIN) must never be exposed.

## 3. Scope

### 3.1 In scope (Release 1)

| # | Capability | Source story |
| --- | --- | --- |
| S1 | Submit a new credit card application (basic info, employment info, identity document) | Apply for a new credit card |
| S2 | Calculate or return a customer's credit score and store it on the customer | Customer credit rating |
| S3 | Approve and allocate a card (type and limit by score), or request more documents; create the card number and first-time PIN | Activate credit card |
| S4 | First-time login and change of the default PIN, with audit | First time login |
| S5 | Read the customer profile, credit score and cards | API contract (GET endpoints) |
| S6 | User registration and login for API access (JWT, roles) | Schema: `Users` table, `Customer.UserId` |
| S7 | Upload an image of the identity document (P2, optional for the demo) | Schema: `Document.DocImg` |
| S8 | (P1) Get a score from an external credit bureau, with a fallback to the slide rules | Slides ("if credit score is available") and responsibility "integrate with third-party services" |

### 3.2 Out of scope

- **[Fact]** Delivering the card and PIN to the customer (post, SMS, email).
- **[Fact]** The workflow after additional documents are requested (uploading them, manual review).
- **[Assumption]** A production credit bureau contract. R1 calls a bureau API that is stubbed with WireMock (the same interface a real bureau would have).
- **[Assumption]** Card transactions, billing, statements, closing a card, and recovering a forgotten PIN.
- **[Assumption]** A customer-facing UI. Release 1 is REST APIs only. A frontend team can build from the OpenAPI spec (CORS is enabled).
- **[Decision]** Microservices, external databases, Docker and cloud deployment. R1 is one application (`mvn spring-boot:run`) with H2.

## 4. Actors

| Actor | Description | Goals |
| --- | --- | --- |
| Applicant / Customer | A new customer of Z Bank | Apply for a card. Change the default PIN. |
| Credit Rating System | `creditscore` module | Return or calculate a credit score. |
| External Credit Bureau | Third-party API | Return an existing credit score for an identity document, if it has one. |
| Z Bank System | `card` module | Approve or reject an application. Issue a card, CVV and first-time PIN. |
| Admin | Bank staff (`Users.Role = ADMIN`) | Run scoring and allocation, view any customer, read the audit events. |
| Auditor (read-only) | Bank staff | Review the PIN and card audit events (records only, no API in R1). |

## 5. End-to-end journey

```
Apply (POST /customers)
   └─► Credit score (POST /customers/{id}/credit-score)
          └─► Allocate card (POST /cards/allocate/{id})
                 ├─ score 50  → ADDITIONAL_DOCUMENTS_REQUIRED (stop, out of scope)
                 └─ otherwise → card ISSUED + first-time PIN (PIN_GENERATED, audited)
                        └─► First-time login (POST /auth/login) → CHANGE_PIN
                               └─► Change PIN (PUT /cards/change-pin) → PIN_CHANGED (audited), card ACTIVE
```

**[Decision]** Before applying, the user registers (`POST /users/register`) and gets a JWT (`POST /users/token`). All business calls send that token. Customers can only see their own data (§6.5).

**[Decision]** Each step is a separate API call, as in the contract. In R1 the service does **not** chain the steps automatically. A client (or a test) calls them in order. The service rejects a call that comes out of order (for example, allocating before a score exists → `409 SCORE_NOT_AVAILABLE`).

## 6. Functional requirements

### 6.1 Apply for a new credit card (FR-APP)

*User story [Fact]: As a new customer, I should be able to apply for a credit card with the Z Bank.*

| ID | Requirement |
| --- | --- |
| FR-APP-01 | The system accepts an application with basic user information (name, date of birth, gender, mobile, email(s), address), employment information (status, type, organisation, total annual income, number of cards held) and one identity document (type, number). |
| FR-APP-02 | Every field passes the mandatory and format checks in section 8 before anything is saved. If any check fails, the system returns 400 with a list of all field errors. |
| FR-APP-03 | The applicant must be at least 18 years old on the application date. |
| FR-APP-04 | One identity document (docType + docNumber) can belong to only one customer. A duplicate returns `409 DUPLICATE_APPLICATION`. |
| FR-APP-05 | On success, the system saves the customer with application status `SUBMITTED` and the document with `verificationStatus = PENDING`. It returns 201 with `customerId` and `createdOn`. |
| FR-APP-06 | **[Fact]** Acceptance: "On providing valid information, do check for user credit rating." **[Decision]** The client starts the credit check by calling `POST /customers/{id}/credit-score` next (section 5). The application response tells the client this is the next step (`nextAction: CREDIT_CHECK`). |
| FR-APP-07 | `GET /customers/{customerId}` returns the full profile, including `cibilScore` (null until scored), address and document. It returns 404 if the customer does not exist. |
| FR-APP-08 | The new customer is linked to the logged-in user (`Customer.UserId`). One user can have only one customer application. A second one returns `409 DUPLICATE_APPLICATION`. |
| FR-APP-09 | (P2) `POST /customers/{id}/document/image` stores an image of the identity document in `Document.DocImg`. JPG, PNG or PDF only, at most 2 MB, checked by file content (not only the extension). It is never returned in the profile; only `hasDocImg: true/false` is shown. |

### 6.2 Customer credit rating (FR-CRS)

*User story [Fact]: As a credit rating system, provide credit score based on customer information.*

| ID | Requirement |
| --- | --- |
| FR-CRS-01 | If the customer already has a numeric credit score (`cibilScore`), the system returns it unchanged with its stored `scoreSource`. |
| FR-CRS-01a | (P1) **[Decision]** (D-17) If no score is stored, the system asks the **external credit bureau** by identity document. If the bureau has a score, that score is used, with `scoreSource = BUREAU`. |
| FR-CRS-02 | If the bureau is not enabled, has no score, or is unavailable (timeout, error, circuit open), the system calculates one with the rules in section 7.1 and returns it with `scoreSource = CALCULATED`. A bureau failure never fails the request. |
| FR-CRS-03 | **[Fact]** Acceptance: "On providing valid customer information, update the customer credit score." The calculated score is saved to the customer's `cibilScore`, and the application status moves to `SCORED`. |
| FR-CRS-04 | The operation is idempotent. Running it again on an unchanged customer returns the same score and does not create duplicate records. |
| FR-CRS-05 | `GET /customers/{id}/credit-score` returns the stored score. If the customer has not been scored yet, it returns `404 SCORE_NOT_AVAILABLE`. |
| FR-CRS-06 | Scoring needs valid inputs: `totalIncome` ≥ 0 and `noOfCards` ≥ 0. Otherwise the system returns `422 INVALID_CUSTOMER_DATA`. |

### 6.3 Activate credit card (FR-CARD)

*User story [Fact]: As a Z Bank system, reject or approve credit card application for the customer.*

| ID | Requirement |
| --- | --- |
| FR-CARD-01 | The system allocates a card type and credit limit from the credit score, using section 7.2. |
| FR-CARD-02 | For score 50 (below the VISA band), the system issues no card. It returns 200 with `allocationStatus = ADDITIONAL_DOCUMENTS_REQUIRED`, and the application status becomes `DOCS_REQUIRED`. |
| FR-CARD-03 | **[Fact]** Acceptance: "Generate card number and First time PIN for the customer." When the application is approved, the system creates a unique 16-digit, Luhn-valid card number, an expiry date (issue month + 3 years), a random 3-digit **CVV** (schema `Cvv`), and a random 6-digit first-time PIN. |
| FR-CARD-04 | The card is saved in `CardDetails` with `cardStatus = ISSUED`, `firstTimeLogin = true` (shown in the API as `pinStatus = PIN_GENERATED`), `approvedBy = SYSTEM` and `approvedDate`. The system writes the audit event **`PIN GENERATED`**. |
| FR-CARD-05 | No response, log or audit record ever contains the full card number, the CVV or the PIN. Responses show only `maskedCardNumber` (`XXXX-XXXX-XXXX-1234`). |
| FR-CARD-06 | Allocation needs a stored score. Without one, it returns `409 SCORE_NOT_AVAILABLE`. |
| FR-CARD-07 | **[Decision]** One active card per customer in R1. A second allocation returns `409 CARD_ALREADY_ISSUED`. |
| FR-CARD-08 | `GET /customers/{id}/cards` lists the customer's cards (masked number, type, expiry, approval data). The list is empty if the customer has none. It returns 404 if the customer does not exist. |
| FR-CARD-09 | **[Assumption]** Handing the card number and PIN to the customer is out of scope. The service passes them (with the CVV) to a `CardDeliveryPort` stub. In the `dev` profile only, the stub writes them to a separate local file so testers can do the login flow. |

### 6.4 First-time login and PIN change (FR-PIN)

*User story [Fact]: As a new credit card customer, I should be able to change default PIN for my credit card with the Z Bank.*

| ID | Requirement |
| --- | --- |
| FR-PIN-01 | `POST /auth/login` checks card number + first-time PIN + document id. On success it returns `actionRequired = CHANGE_PIN` while `pinStatus = PIN_GENERATED`. |
| FR-PIN-02 | `PUT /cards/change-pin` takes card number, first-time PIN, document id, new PIN and confirm-new-PIN. It checks the credentials again; it does not depend on a session from login. |
| FR-PIN-03 | Business rules: the new PIN equals the confirm PIN, differs from the first-time PIN, and is not a trivial PIN (section 8.3). |
| FR-PIN-04 | **[Fact]** Acceptance: "update the PIN and first audit for the customer, PIN GENERATED." On success the system stores the new PIN hash and sets `firstTimeLogin = false` (`pinStatus = PIN_CHANGED`) and `cardStatus = ACTIVE`. It writes the audit event `PIN CHANGED`. The `PIN GENERATED` event from allocation stays as the first audit record for the card. |
| FR-PIN-05 | The PIN can be changed through this flow only once, while `firstTimeLogin = true`. Later attempts return `409 PIN_ALREADY_CHANGED`. |
| FR-PIN-06 | Wrong credentials return `401 INVALID_CREDENTIALS`. The message does not say which field was wrong. |
| FR-PIN-07 | After 3 failed attempts in a row (login and change-pin combined), the card becomes `BLOCKED` and later attempts return `423 CARD_LOCKED`. A success resets the counter. Each failure is audited. |

### 6.5 User accounts and access (FR-USR), new in 0.2

*Source [Fact]: schema table `Users(Id, UserName, Password, Role)` and `Customer.UserId` foreign key.*

| ID | Requirement |
| --- | --- |
| FR-USR-01 | `POST /users/register` creates a user with `UserName` (unique, 4–50 chars, letters, digits, `.`, `_`) and `Password` (8–64 chars, with at least one upper-case letter, one lower-case letter, one digit and one symbol). Self-registration always gets `Role = CUSTOMER`. |
| FR-USR-02 | `POST /users/token` returns a signed JWT (expiry 30 minutes) with claims `sub` (user id), `role` and `customerId` (once applied). Wrong credentials return `401 INVALID_CREDENTIALS`. |
| FR-USR-03 | Passwords are stored only as BCrypt hashes. |
| FR-USR-04 | Access rules: a CUSTOMER may read only their own customer, score and cards, and may apply once. Scoring and allocation may be called by ADMIN, or by the customer for their own record **[Decision]** (D-14). ADMIN may read any record. Otherwise `403 FORBIDDEN`. |
| FR-USR-05 | `/auth/login` and `/cards/change-pin` (card + PIN credentials) also need a valid user JWT, and the card must belong to that user's customer. Otherwise the request fails with the same generic `401`. |
| FR-USR-06 | ADMIN accounts are created at deployment (seeded, with the password taken from an environment variable). There is no API to create an admin. |

## 7. Business rules

### 7.1 Credit score rules (BR-SCORE)

| Order | Condition | Score | Source |
| --- | --- | --- | --- |
| 0 | Customer already has a numeric score | that value | **[Fact]** |
| 1 | `noOfCards` ≥ 2 | 300 | **[Fact]** |
| 2 | `totalIncome` > 200,000 | 500 | **[Fact]** |
| 3 | 50,000 ≤ `totalIncome` ≤ 200,000 | 150 | **[Fact]** for 50k < x < 200k. Boundaries are a **[Decision]** (D-02) |
| 4 | `totalIncome` < 50,000 | 50 | **[Fact]** |

The first matching rule wins (D-01).

Worked examples:

| noOfCards | totalIncome | Score | Rule |
| --- | --- | --- | --- |
| 3 | 250,000 | 300 | 1 (cards rule wins over salary) |
| 1 | 250,000 | 500 | 2 |
| 0 | 200,000 | 150 | 3 (boundary) |
| 1 | 75,000 | 150 | 3 (contract example) |
| 0 | 50,000 | 150 | 3 (boundary) |
| 0 | 49,999.99 | 50 | 4 |

### 7.2 Card allocation rules (BR-ALLOC)

| Credit score | Outcome | Card type | Credit limit (USD) |
| --- | --- | --- | --- |
| 500 | Approve | PLATINUM | 40,000 |
| 300 | Approve | GOLD | 20,000 |
| 150 | Approve | VISA | 10,000 |
| 50 | Request additional documents | (none) | (none) |

**[Decision]** (D-03) Bureau scores can be any number, so the table is used as bands: ≥ 500 → PLATINUM, ≥ 300 → GOLD, ≥ 150 → VISA, < 150 → additional documents. For the four calculated values this gives exactly the slide's results.

### 7.3 Status models

| Entity | States |
| --- | --- |
| Application (on Customer) | `SUBMITTED → SCORED → APPROVED` or `SCORED → DOCS_REQUIRED` |
| Card | `ISSUED → ACTIVE` (after PIN change), `ISSUED/ACTIVE → BLOCKED` (lockout) |
| PIN | `PIN_GENERATED → PIN_CHANGED` |
| Document verification | `PENDING` (R1 never changes it. Verification is out of scope.) |
| `CardDetails.firstTimeLogin` | `true` at issue → `false` after the PIN change (the API shows this as `pinStatus`) |

## 8. Validation rules

### 8.1 Application fields (mandatory and format)

| Field | Mandatory | Rule |
| --- | --- | --- |
| firstName, lastName | Yes | 1–100 chars (schema `Varchar(100)`), letters, spaces, `'` and `-` only |
| middleName | No | Same pattern, 0–100 chars |
| dateOfBirth | Yes | ISO date-time, in the past, age ≥ 18, age ≤ 100 |
| gender | Yes | `M`, `F`, `O` |
| mobile | Yes | 10 digits, starting 6–9 (Indian mobile format, as in the contract) **[Assumption]**. Sent as a string in JSON and stored as `BigInt` (schema). |
| emailAddress1 | Yes | Valid email, ≤ 100 chars |
| emailAddress2 | No | Valid email. Must differ from emailAddress1. |
| empStatus | Yes | `ACTIVE`, `INACTIVE`, `RETIRED`, `STUDENT` **[Assumption]** |
| empType | Yes | `SALARIED`, `SELF_EMPLOYED`, `UNEMPLOYED` **[Assumption]** |
| orgName | Yes when empType ≠ UNEMPLOYED | 2–100 chars |
| totalIncome | Yes | Decimal ≥ 0, ≤ 2 fraction digits, ≤ 999,999,999.99. Annual USD (D-04) |
| noOfCards | Yes | Integer 0–20 |
| address.addressLine1 | Yes | 1–255 chars (schema `Varchar(255)`) |
| address.addressLine2 | No | ≤ 255 chars |
| address.adrsType | Yes | `PERMANENT`, `CURRENT`, `OFFICE` |
| address.city, state, country | Yes | 2–50 chars, letters and spaces |
| address.pincode | Yes | 6 digits, first digit 1–9 **[Assumption]** (stored as `varchar(15)` in the schema, so international postcodes fit later) |
| document.docType | Yes | `PASSPORT`, `PAN`, `AADHAAR`, `DRIVING_LICENCE`, `VOTER_ID` |
| document.docNumber | Yes | Pattern per type (8.2) |
| document.verificationStatus | No | Ignored on input. The server always sets `PENDING`. |

### 8.2 Identity document number patterns **[Assumption]**

| docType | Pattern | Example |
| --- | --- | --- |
| PASSPORT | `^[A-Z][0-9]{7}$` | P1234567 |
| PAN | `^[A-Z]{5}[0-9]{4}[A-Z]$` | ABCDE1234F |
| AADHAAR | `^[2-9][0-9]{11}$` | 234567890123 |
| DRIVING_LICENCE | `^[A-Z]{2}[0-9]{2}[0-9A-Z]{11,13}$` | TS0920190001234 |
| VOTER_ID | `^[A-Z]{3}[0-9]{7}$` | ABC1234567 |

### 8.3 PIN and card fields

| Field | Rule |
| --- | --- |
| cardNumber | 16 digits, Luhn-valid |
| firstTimePin, newPin, confirmNewPin | 6 digits **[Decision]** (D-11). The contract examples are 6 digits. |
| documentId | Mandatory (see D-06) |
| newPin | ≠ firstTimePin. Not all digits the same (`111111`). Not a run of consecutive digits going up or down (`123456`, `654321`). |
| confirmNewPin | Must equal newPin |

## 9. Non-functional requirements

| ID | Area | Requirement |
| --- | --- | --- |
| NFR-01 | Security | PINs, CVVs and user passwords are stored only as BCrypt hashes (cost 10 or more). Card numbers are encrypted at rest (AES-GCM) and found through an HMAC hash. |
| NFR-02 | Security | No PAN, PIN or full identity-document number in logs. The masking is unit-tested. |
| NFR-03 | Security | Card numbers and PINs come from `SecureRandom`. |
| NFR-04 | Security | Credential failures get one generic message (FR-PIN-06), and cards lock (FR-PIN-07). |
| NFR-05 | Performance | p95 < 300 ms per endpoint on a single instance with H2, at 50 concurrent users **[Assumption]**. |
| NFR-06 | Reliability | Each write endpoint runs in one transaction. Allocation cannot create two cards (unique constraint plus a status check). |
| NFR-07 | Auditability | PIN GENERATED, PIN CHANGED, PIN FAILED and CARD BLOCKED events are append-only, with timestamp, actor and card id. |
| NFR-08 | Quality | Functional style (Java 17 streams, `Optional`, records, lambdas). Development is test-first (TDD). At least 85% line coverage in the service and rule packages. |
| NFR-09 | Error handling | Every error uses the standard error envelope (API contract §2). No stack traces reach the client. |
| NFR-10 | Architecture | One Spring Boot application (a layered monolith with one package per feature: `user`, `customer`, `creditscore`, `card`, `auth`, `audit`). One **H2** database (file mode for the demo, in-memory for tests). |
| NFR-11 | Scalability | Auth is a JWT, so the app keeps no session state. Indexes on every lookup column, no N+1 queries. |
| NFR-12 | Resilience | (P1) The bureau call has a 2 s timeout, 2 retries and a circuit breaker. A bureau failure falls back to the slide rules (FR-CRS-02). |
| NFR-13 | Observability | Spring Boot Actuator (`/actuator/health`, `/actuator/metrics`). Every request gets a correlation id, which is logged and returned in every error response. |
| NFR-14 | Delivery | (P1) Every push runs CI (GitHub Actions): build, tests and a coverage gate. The app runs with `mvn spring-boot:run` or `java -jar`. |
| NFR-15 | Maintainability | Common code standards, automatic formatting, a pull request template and review checklist ([HACKATHON-PLAN.md §5](HACKATHON-PLAN.md)). |

## 10. Acceptance criteria (Given/When/Then)

| ID | Scenario |
| --- | --- |
| AC-01 | **Given** a valid application **When** POST /customers **Then** 201, a `customerId` is returned, the customer is `SUBMITTED` and the document is `PENDING`. |
| AC-02 | **Given** a missing `firstName` and a bad `mobile` **When** POST /customers **Then** 400 `VALIDATION_FAILED` with both field errors. |
| AC-03 | **Given** a document already used by another customer **When** POST /customers **Then** 409 `DUPLICATE_APPLICATION`. |
| AC-04 | **Given** an applicant aged 17 **When** POST /customers **Then** 400, field `dateOfBirth`. |
| AC-05 | **Given** a customer with no score, 1 card and income 75,000 **When** POST credit-score **Then** 150, `CALCULATED`, and the score is stored. |
| AC-06 | **Given** a customer with a bureau score of 720 **When** POST credit-score **Then** 720, `BUREAU`, unchanged. |
| AC-07 | **Given** 3 cards and income 250,000 **When** scored **Then** 300. |
| AC-08 | **Given** score 500 / 300 / 150 **When** allocate **Then** 201 PLATINUM 40k / GOLD 20k / VISA 10k, `ISSUED`, `PIN_GENERATED`, and audit `PIN GENERATED` is written. |
| AC-09 | **Given** score 50 **When** allocate **Then** 200 `ADDITIONAL_DOCUMENTS_REQUIRED`, and no card is created. |
| AC-10 | **Given** a customer who is not scored **When** allocate **Then** 409 `SCORE_NOT_AVAILABLE`. |
| AC-11 | **Given** a customer who already has a card **When** allocate **Then** 409 `CARD_ALREADY_ISSUED`. |
| AC-12 | **Given** a valid card number, first PIN and document **When** login **Then** 200 `actionRequired = CHANGE_PIN`. |
| AC-13 | **Given** valid credentials and matching new PINs **When** change-pin **Then** 200 `PIN_CHANGED`, the card is `ACTIVE` and audit `PIN CHANGED` is written. |
| AC-14 | **Given** newPin ≠ confirmNewPin **When** change-pin **Then** 400 `VALIDATION_FAILED`, field `confirmNewPin`. |
| AC-15 | **Given** 3 wrong first-time PINs **When** a 4th attempt is made **Then** 423 `CARD_LOCKED`. |
| AC-16 | **Given** the PIN was already changed **When** change-pin again **Then** 409 `PIN_ALREADY_CHANGED`. |
| AC-17 | **Given** any response or log line **Then** it contains no full card number, CVV or PIN (checked by a test). |
| AC-18 | **Given** a new user **When** register then token **Then** 201 and a JWT with `role = CUSTOMER`. |
| AC-19 | **Given** customer A's token **When** GET /customers/{B} **Then** 403 `FORBIDDEN`. |
| AC-20 | **Given** no token or an expired token **When** any business endpoint is called **Then** 401 `UNAUTHENTICATED`. |
| AC-21 | (P1) **Given** the bureau has a score of 720 for the document **When** POST credit-score **Then** 720, `BUREAU`, and the score is stored. |
| AC-22 | (P1) **Given** the bureau is down (timeout) **When** POST credit-score **Then** 200 with the calculated score, `CALCULATED`, and a warning is logged with the correlation id. |
| AC-23 | **Given** a card is issued **Then** `CardDetails.Cvv` and `Pin` hold BCrypt hashes and `firstTimeLogin = true`. |

## 11. Decisions on gaps in the source inputs

| ID | Gap | Default **[Decision]** | Status |
| --- | --- | --- | --- |
| D-01 | The "≥2 cards → 300" rule overlaps the salary rules | Rules are checked in slide order, and the cards rule comes first | **[Open]** |
| D-02 | Income of exactly 200,000 or exactly 50,000 is not covered | 50,000 ≤ x ≤ 200,000 → 150 | **[Open]** |
| D-03 | Allocation lists exact scores, but bureau scores can be any number | Use the table as bands (≥500 / ≥300 / ≥150 / else) | **[Open]** |
| D-04 | Unit of `totalIncome` | Annual income in USD (the slide uses `$`) | **[Open]** |
| D-05 | `emailAdress2` typo in the contract | Document `emailAddress2`. Also accept `emailAdress2` on input (deprecated alias). | **[Open]** |
| D-06 | Login `documentId` is `301` (an internal id), but the slide says "Document Id (provided during apply)", which means `docNumber` | Accept `documentNumber` (string, as given at apply). Also accept the numeric internal `documentId` for compatibility with the contract. One of the two is required. | **[Open]** |
| D-07 | Login and change-pin both carry the first-time PIN | change-pin checks the credentials again itself. There is no session token in R1. | **[Decision]** |
| D-08 | The contract has no error format | Standard error envelope (API contract §2) | **[Decision]** |
| D-09 | Duplicate application or duplicate allocation | Both return 409 | **[Decision]** |
| D-10 | Lockout policy not specified | 3 failed attempts in a row → BLOCKED | **[Open]** |
| D-11 | PIN length not specified | 6 digits (as in the contract examples) | **[Open]** |
| D-12 | The slide says "first audit … PIN GENERATED", but the PIN change happens later | `PIN GENERATED` is written at allocation, and `PIN CHANGED` at change-pin | **[Decision]** |
| D-13 | The `/cards/allocate/{customerId}` path is not REST style (the rest use /customers/{id}/…) | Keep it as in the contract | **[Decision]** |
| D-14 | Who may call scoring and allocation | ADMIN, or the customer for their own record (so the demo works with one token) | **[Open]** |
| D-15 | The schema stores `Pin` and `Cvv` as plain columns | Keep the column names, but store BCrypt hashes. The CVV is never shown again after issue. | **[Decision]** |
| D-16 | The schema has `firstTimeLogin` (true/false); the contract has `pinStatus` | Store `firstTimeLogin`. The API keeps `pinStatus` (`PIN_GENERATED` when true, `PIN_CHANGED` when false). | **[Decision]** |
| D-17 | "If credit score is available" — available from where? | First the stored `cibilScore`, then the external bureau, then the calculated rules | **[Decision]** |
| D-18 | `DocImg` stored as a Blob in the database | Keep it as in the schema for R1 (≤ 2 MB). Object storage is future work. | **[Decision]** |
| D-19 | The schema has no columns for credit limit, card status, failed attempts or score source, and no audit table | Add them, marked as additions (§13) | **[Decision]** |
| D-20 | The API exchanges `mobile` as a string, but the schema stores `BigInt` | Validate as a string, store as a number (a leading zero is impossible because the first digit is 6–9) | **[Decision]** |

## 12. Assumptions and risks

- **[Assumption]** There is one bank and one currency (USD), and amounts are not converted.
- **[Assumption]** JWTs are signed by the app with an HS256 secret from configuration. Moving to an identity provider (Keycloak, OAuth2) is future work.
- **Risk:** Half a day for 4 people is tight. **Mitigation:** the P0/P1/P2 cut in [HACKATHON-PLAN.md](HACKATHON-PLAN.md), and one shared application (no service wiring). The full journey must work before anything in P1 is started.
- **Risk:** The PIN and card-number delivery stub (FR-CARD-09) could leak secrets if it were enabled in production. **Mitigation:** the stub is `dev`-profile only, and a startup check refuses to start if it is enabled in any other profile.

## 13. Alignment with the Customer Master Data Schema

| Schema table | Package | Schema columns (all kept) | Added in this design |
| --- | --- | --- | --- |
| `Users` | `user` | Id, UserName, Passsword (spelled `Password` in the code, see note), Role | `CreatedOn` |
| `Customer` | `customer` | Id, FirstName, MiddleName, LastName, DateOfBirth, Gender, Mobile, EmailAddress1, EmailAdress2, EmpStatus, EmpType, OrgName, TotalIncome, cibilScore, NoOfCards, CreatedOn, UserId | `ScoreSource`, `ApplicationStatus` |
| `Address` | `customer` | Id, AddressLine1, AddressLine2, City, State, Country, Pincode, CustId, AdrsType | — |
| `Document` | `customer` | Id, DocType, DocNumber, VerificationStatus, DocImg, CustId | `DocNumberHash` (for the duplicate check) |
| `CardDetails` | `card` | Id, CardNumber, CardType, Pin, ExpDate, Cvv, CustId, ApprovedDate, ApprovedBy, firstTimeLogin | `CardNumberHash`, `Last4`, `CreditLimit`, `CardStatus`, `FailedAttempts` |
| — | `audit` | — | `AuditEvent` table |

Note: the schema spells the column `Passsword` and `EmailAdress2`. The database keeps the schema's column names (`@Column(name = "EmailAdress2")`). The Java and JSON names use the correct spelling. `CardDetails.CustId` is a foreign key to `Customer.Id` (same H2 database).

## 14. Changelog from 0.1

1. Architecture (one application, H2), resilience, observability, delivery and maintainability requirements (NFR-10 to NFR-15).
2. User accounts, JWT and access rules (§6.5, S6, AC-18 to AC-20).
3. External credit bureau as a third-party integration with a fallback (FR-CRS-01a, FR-CRS-02, AC-21, AC-22).
4. CVV generation (FR-CARD-03, AC-23). `firstTimeLogin` (D-16).
5. Document image upload (FR-APP-09, P2).
6. Lengths and types match the schema (§8.1). Schema alignment table (§13).
7. Decisions D-14 to D-20.
