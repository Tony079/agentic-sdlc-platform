# Technical Design Document: Z Bank Credit Card Application

**Version:** 0.2 (supersedes [v0.1](TDD-v0.1.md)) **Status:** Draft for review **Implements:** [PRD-v0.2.md](PRD-v0.2.md), [API-Contract-v1.2.md](API-Contract-v1.2.md)
**Stack:** Java 17, Spring Boot 3.3 (Web, Validation, Data JPA, Security, Actuator), **H2**, JJWT, Maven. P1 extras: OpenFeign + Resilience4j (bureau client), WireMock (tests), GitHub Actions.

Labels: **[Fact]**, **[Assumption]**, **[Decision]**, **[Open]**.

**What changed from v0.1:** the data model follows the *Customer Master Data Schema* (Users, `Cvv`, `DocImg`, `firstTimeLogin`, exact names). JWT login and access rules are added. There is an optional credit bureau client (P1). The architecture is unchanged: **one Spring Boot application, one H2 database** **[Decision]**.

---

## 1. Goals

| Goal | How it is met | Section |
| --- | --- | --- |
| Correct, deterministic business rules | The rules are pure functions, with tests for every boundary | §5, §6 |
| Functional style, JDK 8+ (slide requirement) | Records, `Optional`, streams, `Function`/`Predicate` rule lists, sealed results, `switch` expressions | throughout |
| Secure PIN, CVV and card data | BCrypt, AES-GCM + HMAC, masking, lockout, JWT | §4 |
| Can be built by 4 people in half a day | Feature packages with clear boundaries, one owner each ([HACKATHON-PLAN](HACKATHON-PLAN.md)) | §2 |
| Simple to run and demo | `mvn spring-boot:run` → H2 + Swagger UI. No other infrastructure. | §11 |
| Test-first (TDD) | Small pure rule classes, swappable generators and `Clock` | §8 |

## 2. Architecture

**[Decision]** A layered monolith with one package per feature. Each package follows the same pattern: `controller → service → repository → entity`. Packages call each other only through **service classes** (never through another package's repository), so they stay cleanly separated and could be split out later.

```
                     ┌────────────────── Spring Boot app :8080  (/api/v1) ──────────────────┐
 Postman / Swagger ─►│ JwtAuthFilter · CorrelationIdFilter · Bean Validation · ExceptionHandler │
                     │                                                                         │
                     │  user ──► customer ◄── creditscore ──► (P1) BureauClient ─┐             │
                     │              ▲               │                            │             │
                     │              └──── card ◄────┘   auth(PIN) ──► card       │             │
                     │                     │                                     │             │
                     │                   audit                                   │             │
                     └──────────────────────┬──────────────────────────────────┬─┘             │
                                            ▼                                  ▼
                                    H2 (file: ./data/zbank)          credit bureau (WireMock, P1)
```

### 2.1 Package layout

```
com.zbank.creditcard
├── CreditCardApplication.java
├── common/       ApiResponse<T>, ErrorResponse, ErrorCode, BusinessException (+subclasses),
│                 GlobalExceptionHandler, CorrelationIdFilter, Masking, CryptoService (AES-GCM, HMAC)
├── config/       SecurityConfig, JwtProperties, ClockConfig, OpenApiConfig, DataSeeder (ADMIN user)
├── user/         UserController (/users/register, /users/token), UserService, JwtService, User, UserRepository
├── customer/     CustomerController, CustomerService, Customer, Address, Document, repositories, dto/,
│   └── validation/  @Adult, @ValidDocNumber, @OrgNameRequired, DocumentPatterns
├── creditscore/  CreditScoreController, CreditScoreService, CreditScoreCalculator, ScoreRule,
│   └── bureau/      BureauClient, BureauGateway (P1; off by default: zbank.bureau.enabled=false)
├── card/         CardController, CardAllocationService, CardTierPolicy, CardType, CardDetails,
│                 CardDetailsRepository, CardNumberGenerator, CvvGenerator, PinGenerator, Luhn, CardDeliveryPort
├── auth/         AuthController (/auth/login, /cards/change-pin), PinService, PinPolicy, LockoutPolicy, @FieldsMatch
└── audit/        AuditEvent, AuditEventType, AuditEventRepository, AuditService
```

Who calls whom (service level): `creditscore → customer`, `card → customer, audit`, `auth → card, customer, audit`, `customer → user`. There are no cycles. **[Decision]** An ArchUnit test (P1) enforces both rules: no access to another package's repository, and no cycles.

### 2.2 Main flows

```
1. POST /users/register → POST /users/token                      → JWT {sub=userId, role=CUSTOMER, customerId=null}
2. POST /customers (JWT)   validate → user has no customer yet → doc not duplicate (DocNumberHash)
                           → save Customer(UserId), Address, Document(PENDING), status SUBMITTED → 201
   POST /users/token again → JWT now carries customerId
3. POST /customers/{id}/credit-score
       stored cibilScore? → return it
       else (P1, if enabled) bureau by document → 200 score → BUREAU | 404/error/timeout → fall through
       else CreditScoreCalculator → CALCULATED → save cibilScore, ScoreSource, status SCORED
4. POST /cards/allocate/{id}   (one @Transactional, customer row locked PESSIMISTIC_WRITE)
       no score → 409 · already has a card → 409
       CardTierPolicy.tierFor(score): empty → DOCS_REQUIRED (200) | present → PAN + CVV + PIN →
       save CardDetails(firstTimeLogin=true) → audit PIN_GENERATED → CardDeliveryPort → APPROVED (201)
5. POST /auth/login | PUT /cards/change-pin   (JWT; the card must belong to the JWT's customerId)
       BLOCKED → 423 · firstTimeLogin=false → 409 · doc + BCrypt PIN check (failure → counter, lockout, audit)
       change-pin: PinPolicy → Pin=bcrypt(new), firstTimeLogin=false, CardStatus=ACTIVE → audit PIN_CHANGED
```

## 3. Data model (H2)

**[Decision]** Table and column names follow the *Customer Master Data Schema*. Columns this design adds are marked ➕. The schema is created by `schema.sql` with `spring.jpa.hibernate.ddl-auto=validate`, so the constraints and starting ids (customer 1001, address 201, document 301, card 501) are exact. H2 runs in `MODE=PostgreSQL`, so the same SQL would work on Postgres later if ever needed.

```
users 1───0..1 customer 1───1 address
                   │ 1───1 document
                   └ 1───* card_details 1───* audit_event
```

| Table | Columns (schema columns first, then ➕ additions) |
| --- | --- |
| `users` | Id BIGINT PK identity · UserName VARCHAR(100) NN UNIQUE · Passsword VARCHAR(100) NN (BCrypt; schema spelling kept for the column, the Java field is `password`) · Role VARCHAR(100) NN `CUSTOMER/ADMIN` · ➕ CreatedOn TIMESTAMP |
| `customer` | Id BIGINT PK identity(1001) · FirstName VARCHAR(100) NN · MiddleName VARCHAR(100) · LastName VARCHAR(100) NN · DateOfBirth TIMESTAMP NN · Gender VARCHAR(1) NN · Mobile BIGINT NN · EmailAddress1 VARCHAR(100) NN · EmailAdress2 VARCHAR(100) · EmpStatus VARCHAR(50) NN · EmpType VARCHAR(50) NN · OrgName VARCHAR(100) · TotalIncome DECIMAL(12,2) NN CHECK ≥0 · cibilScore BIGINT · NoOfCards SMALLINT NN CHECK 0–20 · CreatedOn TIMESTAMP NN · UserId BIGINT NN **FK→users UNIQUE** · ➕ ScoreSource VARCHAR(10) · ➕ ApplicationStatus VARCHAR(20) NN · ➕ Version BIGINT |
| `address` | Id BIGINT PK identity(201) · AddressLine1 VARCHAR(255) NN · AddressLine2 VARCHAR(255) · City/State/Country VARCHAR(50) NN · Pincode VARCHAR(15) NN · CustId BIGINT NN FK→customer UNIQUE · AdrsType VARCHAR(15) NN |
| `document` | Id BIGINT PK identity(301) · DocType VARCHAR(50) NN · DocNumber VARCHAR(100) NN (**AES-GCM encrypted**) · VerificationStatus VARCHAR(50) NN · DocImg BLOB (≤ 2 MB, P2) · CustId BIGINT NN FK→customer UNIQUE · ➕ DocNumberHash CHAR(64) NN · **UNIQUE(DocType, DocNumberHash)** |
| `card_details` | Id BIGINT PK identity(501) · CardNumber VARCHAR(100) NN (**AES-GCM encrypted**) · CardType VARCHAR(10) NN · Pin VARCHAR(100) NN (**BCrypt**) · ExpDate VARCHAR(10) NN `yyyy-MM` · Cvv VARCHAR(100) NN (**BCrypt**) · CustId BIGINT NN FK→customer · ApprovedDate TIMESTAMP NN · ApprovedBy VARCHAR(10) NN · firstTimeLogin BOOLEAN NN · ➕ CardNumberHash CHAR(64) NN UNIQUE · ➕ Last4 CHAR(4) · ➕ CreditLimit INT NN · ➕ CardStatus VARCHAR(10) NN · ➕ FailedAttempts SMALLINT NN DEFAULT 0 · ➕ Version BIGINT |
| ➕ `audit_event` | Id BIGINT PK · CardId FK · CustId · EventType VARCHAR(30) · Actor VARCHAR(30) · CorrelationId VARCHAR(36) · OccurredAt TIMESTAMP. Insert-only (the repository has no update or delete methods). Never holds a PAN, PIN or CVV. |

Indexes: `card_details(CustId)`, `card_details(CardNumberHash)` unique, `document(DocType, DocNumberHash)` unique, `customer(UserId)` unique, `audit_event(CardId, OccurredAt)`.

**One card per customer** (FR-CARD-07): checked in the service while the customer row is locked with `PESSIMISTIC_WRITE`. H2 does not support partial indexes, so the lock is what makes this safe when two requests arrive at once.

H2 settings:

| Profile | URL | Notes |
| --- | --- | --- |
| `dev` (demo) | `jdbc:h2:file:./data/zbank;MODE=PostgreSQL;AUTO_SERVER=TRUE` | Data survives restarts. H2 console at `/h2-console`, **dev only**. |
| `test` | `jdbc:h2:mem:test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1` | Fresh database per test context |

## 4. Security

| Concern | Design |
| --- | --- |
| Authentication | `POST /users/token` checks the password with BCrypt and returns an HS256 JWT (JJWT, 30 min) with claims `sub`, `role`, `customerId`. `JwtAuthFilter` (Spring Security, stateless) validates the token on every request except `/users/register`, `/users/token`, `/swagger-ui/**`, `/v3/api-docs/**`, `/actuator/health` and `/h2-console/**` (dev only). |
| Authorisation | `@PreAuthorize("hasRole('ADMIN') or #customerId == authentication.principal.customerId")` on the customer, score, allocate and cards endpoints (FR-USR-04). On `/auth/login` and `/cards/change-pin` the card's `CustId` must equal the JWT `customerId`; otherwise the response is the generic 401. |
| Admin user | Seeded at startup by `DataSeeder`, with the password from `ZBANK_ADMIN_PASSWORD`. Startup fails if that variable is missing outside `dev`. |
| Passwords, PIN, CVV | BCrypt (cost 10 for passwords, 12 for PIN and CVV). Generated with `SecureRandom`. |
| Card number and document number | AES-256-GCM (random IV per value) for storage, and HMAC-SHA256 for lookup and uniqueness. Keys come from `ZBANK_AES_KEY` / `ZBANK_HMAC_KEY`. The dev profile has clearly marked demo keys. |
| Brute force | 3 failures in a row → card BLOCKED. The counter is saved in a `REQUIRES_NEW` transaction so the error rollback does not undo it. `/users/token` and `/auth/**` have a simple limit per IP (Bucket4j in memory, 10/min) (P1). |
| Card enumeration | One generic 401 response, and a dummy BCrypt check runs for unknown cards so timing gives nothing away |
| Logging | `Masking` utilities. Request bodies are never logged. `CardSecrets` has a masked `toString()`. A test checks the captured logs for any PAN, CVV or PIN. |
| Delivery stub | `CardDeliveryPort`: `NoOpCardDelivery` by default. `DevFileCardDelivery` (`@Profile("dev")`) writes the PAN, CVV and PIN to `./data/delivered-cards.txt` so testers can do the login flow. Startup fails if it is active in any other profile. |
| Upload (P2) | `DocImg`: JPG/PNG/PDF checked by file signature (magic bytes), ≤ 2 MB. Never returned. |
| CORS | Allowed origins from config, for a future frontend. |

## 5. Credit score

### 5.1 Rules: pure functions (same as v0.1)

```java
@FunctionalInterface
interface ScoreRule extends Function<ScoringInput, Optional<Integer>> {
    static ScoreRule when(Predicate<ScoringInput> p, int score) {
        return in -> p.test(in) ? Optional.of(score) : Optional.empty();
    }
}

record ScoringInput(int noOfCards, BigDecimal annualIncome) {}

@Component
class CreditScoreCalculator {
    private static final BigDecimal HIGH = new BigDecimal("200000");
    private static final BigDecimal LOW  = new BigDecimal("50000");

    private static final List<ScoreRule> RULES = List.of(
        ScoreRule.when(in -> in.noOfCards() >= 2, 300),                       // D-01: checked first
        ScoreRule.when(in -> in.annualIncome().compareTo(HIGH) > 0, 500),
        ScoreRule.when(in -> in.annualIncome().compareTo(LOW) >= 0, 150),     // D-02: 50k..200k inclusive
        ScoreRule.when(in -> true, 50));

    int calculate(ScoringInput in) {
        return RULES.stream().map(r -> r.apply(in)).flatMap(Optional::stream)
                    .findFirst().orElseThrow();
    }
}
```

### 5.2 Service

```java
@Transactional
public ScoreResult score(long customerId) {
    Customer c = customerService.getForUpdate(customerId);
    return Optional.ofNullable(c.getCibilScore())
        .map(s -> new ScoreResult(customerId, s, c.getScoreSource()))                 // FR-CRS-01 (idempotent)
        .or(() -> bureau.lookup(c.getDocument()).map(s -> save(c, s, BUREAU)))        // FR-CRS-01a (P1)
        .orElseGet(() -> save(c, calculator.calculate(toInput(c)), CALCULATED));      // FR-CRS-02
}
```

### 5.3 (P1) Credit bureau client: third-party integration

- `BureauGateway` is an interface with two implementations. `NoBureau` (the default, `zbank.bureau.enabled=false`) always returns `Optional.empty()`. `HttpBureauGateway` uses Spring `RestClient` (or OpenFeign) with a connect timeout of 1 s and a read timeout of 2 s, and Resilience4j `@Retry` (2 retries on IOException/5xx) and `@CircuitBreaker` (50% failures over 10 calls → open for 30 s). Its fallback is `Optional.empty()`, so the request still succeeds with a calculated score.
- The call is `GET {zbank.bureau.url}/v1/scores?docType=&docNumber=` → `200 {"score":720}` or `404`.
- Tests use **WireMock** (`@WireMockTest`): 200 → BUREAU, 404 → CALCULATED, 500 / a 5 s delay → CALCULATED, and the circuit opens after repeated failures.
- For the demo, the WireMock standalone JAR runs with `wiremock/mappings/*.json` (document `P7200000` → 720, `P9999999` → slow). This stays optional; the app works without it.

## 6. Card allocation, generation and PIN

```java
enum CardType {
    PLATINUM(500, 40_000), GOLD(300, 20_000), VISA(150, 10_000);
    final int minScore; final int limit;
    CardType(int minScore, int limit) { this.minScore = minScore; this.limit = limit; }
}

@Component
class CardTierPolicy {
    private static final NavigableMap<Integer, CardType> BANDS = Arrays.stream(CardType.values())
        .collect(Collectors.toMap(c -> c.minScore, Function.identity(), (a, b) -> a, TreeMap::new));

    Optional<CardType> tierFor(int score) {                       // D-03 banding
        return Optional.ofNullable(BANDS.floorEntry(score)).map(Map.Entry::getValue);
    }
}

sealed interface AllocationResult permits Issued, DocumentsRequired {}
record Issued(CardDetails card) implements AllocationResult {}
record DocumentsRequired(long customerId) implements AllocationResult {}
```

| Generator (interface, `SecureRandom`) | Output | Notes |
| --- | --- | --- |
| `CardNumberGenerator` | 16-digit, Luhn-valid PAN | BIN per type from config. Uniqueness via `CardNumberHash`, up to 5 retries. |
| `CvvGenerator` | 3 digits `%03d` | BCrypt-hashed at once and handed only to `CardDeliveryPort` |
| `PinGenerator` | 6 digits `%06d` | Trivial PINs (all one digit, a run up or down) are rejected and generated again |
| Expiry | `YearMonth.now(clock).plusYears(3)` | Stored in `ExpDate` |

**PIN service:** the credential check order is BLOCKED → `firstTimeLogin=false` → card belongs to the JWT customer → document matches (`documentNumber` HMAC, or `documentId`) → BCrypt PIN. A failure increments `FailedAttempts`, and the 3rd failure sets `CardStatus=BLOCKED`. Each failure is audited as `PIN_FAILED`, and the block as `CARD_BLOCKED`. `PinPolicy` is a list of `Predicate<String>` checks: new PIN differs from the first-time PIN, is not all one digit, and is not a run up or down. `@FieldsMatch` checks that the new PIN and the confirm PIN are equal.

**Audit events:** `PIN_GENERATED` ("PIN GENERATED", at allocation), `PIN_FAILED`, `CARD_BLOCKED`, `PIN_CHANGED` ("PIN CHANGED"). Each stores the `CorrelationId`.

## 7. Validation and error handling

- Requests are Java `record`s with Jakarta Bean Validation and the custom constraints `@Adult`, `@ValidDocNumber`, `@OrgNameRequired`, `@FieldsMatch`, `@LuhnValid`, `@StrongPassword` and `@ExactlyOneOf` (PRD §8). Business rules are guard methods in the services that throw `BusinessException` subclasses.
- `GlobalExceptionHandler` (`@RestControllerAdvice`) returns the error envelope from API contract §2 for every error. `traceId` is the correlation id. Spring Security's 401 and 403 responses use the same envelope (custom `AuthenticationEntryPoint` and `AccessDeniedHandler`).

| Exception | HTTP | errorCode |
| --- | --- | --- |
| `MethodArgumentNotValidException`, `ConstraintViolationException`, `PinPolicyViolation` | 400 | `VALIDATION_FAILED` (all field errors, values for sensitive fields left out) |
| `HttpMessageNotReadableException`, type mismatch | 400 | `MALFORMED_REQUEST` |
| JWT missing or invalid / `AccessDeniedException` | 401 / 403 | `UNAUTHENTICATED` / `FORBIDDEN` |
| `BusinessException` | from the exception | from the exception |
| `DataIntegrityViolationException` (unique doc / user / card hash) | 409 | `DUPLICATE_APPLICATION` / `USERNAME_TAKEN` |
| `ObjectOptimisticLockingFailureException` | 409 | `CONCURRENT_UPDATE` |
| `MaxUploadSizeExceededException` | 413 | `FILE_TOO_LARGE` |
| `Exception` | 500 | `INTERNAL_ERROR` (generic message) |

## 8. Test strategy (TDD)

| Level | Tools | What |
| --- | --- | --- |
| Unit, pure rules (**written first**) | JUnit 5, AssertJ, `@ParameterizedTest` + `@CsvSource` | `CreditScoreCalculator`, `CardTierPolicy`, `Luhn`, `PinPolicy`, `Masking`, validators (with a fixed `Clock`) |
| Service | Mockito | `UserService`, `CustomerService`, `CreditScoreService`, `CardAllocationService` (with fixed generators so results are predictable), `PinService`, `LockoutPolicy` |
| Web slice | `@WebMvcTest` + `spring-security-test` | Validation → 400 envelope, 401/403 rules, JSON shape, `@JsonAlias("emailAdress2")` |
| Persistence | `@DataJpaTest` (H2) | `schema.sql` matches the entities, unique constraints, starting ids, encrypted columns are not plain text |
| Third-party (P1) | WireMock | Bureau 200 / 404 / 500 / timeout, fallback, circuit breaker |
| End-to-end | `@SpringBootTest(RANDOM_PORT)` + `TestRestTemplate` | register → token → apply → score → allocate → login → change PIN. Lockout flow. Two allocations at once (one 201, one 409). |
| Security | Unit + E2E | No PAN, CVV or PIN in responses or captured logs (AC-17). Customer A cannot read customer B (AC-19). |
| Coverage | JaCoCo | ≥ 85% lines in `creditscore`, `card`, `auth`. `mvn verify` fails below that. |

Boundary tables:

```
CreditScoreCalculatorTest (noOfCards, income, expected)
 3,250000.00,300 | 2,10000.00,300 | 1,250000.00,500 | 0,200000.01,500
 0,200000.00,150 | 1,75000.00,150 | 0,50000.00,150 | 0,49999.99,50 | 0,0.00,50

CardTierPolicyTest (score, expected)
 500,PLATINUM | 720,PLATINUM | 499,GOLD | 300,GOLD | 150,VISA | 149,EMPTY | 50,EMPTY | 0,EMPTY
```

### 8.1 Traceability (PRD → tests)

| PRD | Test class(es) |
| --- | --- |
| FR-USR-01..06, AC-18..20 | `UserControllerTest`, `UserServiceTest`, `JwtServiceTest`, `SecurityRulesTest` |
| FR-APP-01..09, AC-01..04 | `CustomerControllerTest`, `CustomerServiceTest`, `AdultValidatorTest`, `DocNumberValidatorTest` |
| FR-CRS-01..06, AC-05..07, AC-21..22 | `CreditScoreCalculatorTest`, `CreditScoreServiceTest`, `BureauGatewayWireMockTest` (P1) |
| FR-CARD-01..09, AC-08..11, AC-23 | `CardTierPolicyTest`, `CardAllocationServiceTest`, `LuhnTest`, `CardControllerTest`, `ConcurrentAllocationIT` |
| FR-PIN-01..07, AC-12..16 | `PinServiceTest`, `PinPolicyTest`, `LockoutPolicyTest`, `AuthControllerTest` |
| NFR-01..04, AC-17 | `CryptoServiceTest`, `MaskingTest`, `SensitiveDataLeakIT` |
| Full journey | `CreditCardJourneyIT` |

## 9. Performance

- Every lookup uses an index (hash columns, foreign keys, `UserId`). `open-in-view=false`.
- `GET /customers/{id}` uses `@EntityGraph(attributePaths={"address","document"})`, which is one query. `GET /customers/{id}/cards` uses a DTO projection. The `DocImg` blob is loaded lazily and never included in the profile query.
- The app keeps no session state (JWT), and `SecureRandom` and `BCryptPasswordEncoder` are single shared beans.
- BCrypt cost 12 takes about 250 ms. It runs only on allocation, login and change-PIN. **[Open]** Lower it to 10 if the demo feels slow.
- **[Assumption]** No caching is needed at hackathon scale.

## 10. Observability

- `CorrelationIdFilter`: reads `X-Correlation-Id` or creates one, puts it in the MDC, and returns it in the response header and in every error's `traceId`. It is stored on each audit event.
- Log pattern includes the correlation id and user id. PII is masked.
- Actuator: `/actuator/health` (public), plus `/actuator/metrics` and `/actuator/info` (ADMIN only). Custom Micrometer counters: `zbank.cards.issued{type}`, `zbank.pin.failures`, `zbank.score.source{source}`.

## 11. Build, run and CI

```
mvn clean verify                         # tests + JaCoCo gate
mvn spring-boot:run -Dspring-boot.run.profiles=dev
# Swagger UI   http://localhost:8080/api/v1/swagger-ui.html
# H2 console   http://localhost:8080/api/v1/h2-console   (dev only)
```

- Dependencies: `spring-boot-starter-web`, `-validation`, `-data-jpa`, `-security`, `-actuator`, `com.h2database:h2`, `io.jsonwebtoken:jjwt-*`, `springdoc-openapi-starter-webmvc-ui`. Tests: `spring-boot-starter-test`, `spring-security-test`, `jacoco-maven-plugin`. P1: `resilience4j-spring-boot3`, `wiremock-standalone` (test), `bucket4j-core`, `archunit-junit5`. **[Decision]** No Lombok; records and explicit entities keep it plain Java 17.
- Configuration: `application.yml` (common), `application-dev.yml` (H2 file DB, console, demo keys, `DevFileCardDelivery`), `application-test.yml` (H2 in memory, fixed `Clock`).
- (P1) GitHub Actions `.github/workflows/ci.yml`: on push and pull request, set up JDK 17 → `mvn -B verify` → upload the JaCoCo report and test results as artifacts. That is one job, about 2 minutes.
- Demo assets: `postman/zbank-journey.postman_collection.json` (the full journey with JWT and ids saved as variables), `README` run steps.

## 12. Open items

PRD D-01, D-02, D-03, D-04, D-05, D-06, D-10, D-11, D-14. BCrypt cost (§9).
