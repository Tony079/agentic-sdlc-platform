# Technical Design Document: Z Bank Credit Card Application

> **Superseded by [TDD-v0.2.md](TDD-v0.2.md).** Kept for history.

**Version:** 0.1 **Status:** Draft for review **Implements:** [PRD-v0.1.md](PRD-v0.1.md) and [API-Contract-v1.1.md](API-Contract-v1.1.md) **Stack:** Spring Boot 3.3, Java 17, H2, Maven

Labels: **[Fact]**, **[Assumption]**, **[Decision]**, **[Open]**, as in the PRD.

---

## 1. Goals and constraints

| Goal | How it is met |
| --- | --- |
| Correct, deterministic business rules | The rules are pure functions (§5, §6) with tests for every boundary |
| Functional style, JDK 8+ (slide requirement) | Java 17: records, `Optional`, streams, `Function`/`Predicate` rule chains, immutable DTOs, `switch` expressions |
| Security of PIN and card data | BCrypt PIN hashes, AES-GCM card encryption, HMAC lookup, masking, lockout (§8) |
| Testable, TDD | Small rule classes, ports and adapters for randomness, time and delivery (§10) |
| Simple to run | One Spring Boot JAR with H2 in memory. No other infrastructure. |

## 2. Architecture

**[Decision]** A layered monolith with one package per feature. Each package follows the same pattern: controller → service → repository.

```
           ┌──────────────── REST (Spring MVC, Bean Validation) ─────────────────┐
           │ CustomerController  CreditScoreController  CardController  AuthController │
           └───────────────┬─────────────────────────────────────────────────────┘
                           ▼
   CustomerService ─► CreditScoreService ─► CardAllocationService ─► PinService
         │                 │ (CreditScoreCalculator)  │ (CardTierPolicy,          │ (PinPolicy,
         │                 │                          │  CardNumberGenerator,     │  LockoutPolicy)
         │                 │                          │  PinGenerator)            │
         ▼                 ▼                          ▼                           ▼
   CustomerRepository  (same)                 CreditCardRepository          AuditEventRepository
                           └────────────── Spring Data JPA ─► H2 ─────────────┘
   Cross-cutting: GlobalExceptionHandler, CryptoService, Masking, Clock, AuditService, CardDeliveryPort
```

### 2.1 Package layout

```
com.zbank.creditcard
├── CreditCardApplication.java
├── common/        ApiResponse, ErrorResponse, ErrorCode, BusinessException (+ subclasses),
│                  GlobalExceptionHandler, Masking, TraceIdFilter
├── config/        ClockConfig, CryptoConfig, SecurityConfig (PasswordEncoder), OpenApiConfig
├── customer/      CustomerController, CustomerService, Customer, Address, IdentityDocument,
│                  CustomerRepository, IdentityDocumentRepository, dto/*, CustomerMapper
│   └── validation/ @Adult, AdultValidator, @ValidDocNumber, DocNumberValidator, DocumentPatterns
├── creditscore/   CreditScoreController, CreditScoreService, CreditScoreCalculator,
│                  ScoreRule, ScoreResult, ScoreSource
├── card/          CardController, CardAllocationService, CardTierPolicy, CardType, CreditCard,
│                  CreditCardRepository, CardNumberGenerator, Luhn, PinGenerator, dto/*
├── auth/          AuthController, PinService, PinPolicy, LockoutPolicy, dto/*, @FieldsMatch
├── audit/         AuditEvent, AuditEventType, AuditEventRepository, AuditService
└── delivery/      CardDeliveryPort, NoOpCardDelivery (default), DevFileCardDelivery (@Profile("dev"))
```

### 2.2 Request flow (allocate)

1. `CardController.allocate(customerId)` → `CardAllocationService.allocate(id)` runs in one `@Transactional`.
2. Load the customer with a pessimistic write lock (`@Lock(PESSIMISTIC_WRITE)`), so two concurrent allocations cannot both issue a card.
3. Guard: a score must exist (else `ScoreNotAvailableException`), and the customer must not already have a card (else `CardAlreadyIssuedException`).
4. `CardTierPolicy.tierFor(score)` → `Optional<CardType>`.
   - Empty: set the application to `DOCS_REQUIRED`, return `AllocationResult.DocumentsRequired`.
   - Present: create the card number and PIN, encrypt and hash them, save the card, write the audit event `PIN_GENERATED`, call `CardDeliveryPort.deliver(...)`, set the application to `APPROVED`, return `AllocationResult.Issued`.
5. The controller maps the sealed `AllocationResult` to 201 or 200 with a `switch` pattern.

## 3. Data model (H2, JPA)

```
customer 1───1 address
customer 1───1 identity_document
customer 1───* credit_card 1───* audit_event
```

| Table | Columns (type, constraint) |
| --- | --- |
| `customer` | `id` BIGINT PK (sequence starting at 1001), `first_name` VARCHAR(50) NN, `middle_name` VARCHAR(50), `last_name` VARCHAR(50) NN, `date_of_birth` TIMESTAMP NN, `gender` VARCHAR(1) NN, `mobile` VARCHAR(10) NN, `email_address1` VARCHAR(100) NN, `email_address2` VARCHAR(100), `emp_status` VARCHAR(20) NN, `emp_type` VARCHAR(20) NN, `org_name` VARCHAR(100), `total_income` DECIMAL(12,2) NN CHECK ≥0, `no_of_cards` INT NN CHECK 0–20, `cibil_score` INT NULL, `score_source` VARCHAR(10) NULL, `application_status` VARCHAR(20) NN, `created_on` TIMESTAMP NN, `updated_on` TIMESTAMP NN, `version` BIGINT (optimistic lock) |
| `address` | `id` BIGINT PK (start 201), `customer_id` FK UNIQUE NN, `address_line1` NN, `address_line2`, `adrs_type` NN, `city`, `state`, `country` NN, `pincode` INT NN |
| `identity_document` | `id` BIGINT PK (start 301), `customer_id` FK UNIQUE NN, `doc_type` VARCHAR(20) NN, `doc_number_hash` CHAR(64) NN, `doc_number_enc` VARBINARY NN, `doc_number_last4` CHAR(4) NN, `verification_status` NN. **UNIQUE(`doc_type`, `doc_number_hash`)** |
| `credit_card` | `id` BIGINT PK (start 501), `customer_id` FK NN, `card_number_hash` CHAR(64) NN **UNIQUE**, `card_number_enc` VARBINARY NN, `last4` CHAR(4) NN, `card_type` NN, `credit_limit` INT NN, `exp_date` CHAR(7) NN, `card_status` NN, `pin_hash` VARCHAR(60) NN, `pin_status` NN, `failed_attempts` INT NN DEFAULT 0, `approved_by` NN, `approved_date` NN, `version` BIGINT |
| `audit_event` | `id` BIGINT PK, `card_id` FK NN, `customer_id` NN, `event_type` VARCHAR(30) NN, `actor` VARCHAR(30) NN, `details` VARCHAR(255), `occurred_at` TIMESTAMP NN. The app only inserts rows. The repository has no update or delete methods. |

Indexes: `credit_card(customer_id)`, `credit_card(card_number_hash)` (unique), `identity_document(doc_type, doc_number_hash)` (unique), `audit_event(card_id, occurred_at)`.

**[Decision]** The schema comes from `schema.sql` (`spring.jpa.hibernate.ddl-auto=validate`), so the constraints and starting IDs (1001/201/301/501) are exact and match the contract examples. **[Assumption]** Flyway is optional. It can be added later without changing the design.

**[Decision]** The rule "one active card per customer" (FR-CARD-07) is enforced in the service. The data model still allows several cards, so later releases can add more.

## 4. Validation

| Layer | Mechanism | Examples |
| --- | --- | --- |
| Syntax / format | Jakarta Bean Validation on request records | `@NotBlank`, `@Pattern(regexp="^[6-9]\\d{9}$")`, `@Email`, `@Digits(integer=9,fraction=2)`, `@DecimalMin("0")`, `@Min/@Max`, `@Valid` nested |
| Custom field | Custom constraint annotations | `@Adult(min=18,max=100)` on `dateOfBirth` (uses the injected `Clock`), `@LuhnValid` on `cardNumber` |
| Cross-field | Class-level constraints | `@ValidDocNumber` (docNumber matches the pattern for docType, PRD §8.2), `@FieldsMatch(field="newPin", match="confirmNewPin")`, `@OrgNameRequiredUnlessUnemployed`, `@ExactlyOneOf({"documentNumber","documentId"})` |
| Business | Service-level guard functions | Duplicate document, score missing, card already issued, PIN already changed, new PIN = old PIN, trivial PIN, lockout |

Unknown JSON properties are rejected (`spring.jackson.deserialization.fail-on-unknown-properties=true`), except `emailAdress2`, which maps to `emailAddress2` through `@JsonAlias` (D-05). Strings are trimmed by a Jackson `StringDeserializer` customiser. Enum values are case-sensitive.

Request DTOs are Java `record`s, for example:

```java
public record CustomerApplicationRequest(
    @NotBlank @Pattern(regexp = NAME) String firstName,
    @Pattern(regexp = NAME) String middleName,
    @NotBlank @Pattern(regexp = NAME) String lastName,
    @NotNull @Adult LocalDateTime dateOfBirth,
    @NotNull Gender gender,
    @NotBlank @Pattern(regexp = "^[6-9]\\d{9}$") String mobile,
    @NotBlank @Email @Size(max = 100) String emailAddress1,
    @Email @Size(max = 100) @JsonAlias("emailAdress2") String emailAddress2,
    @NotNull EmpStatus empStatus,
    @NotNull EmpType empType,
    @Size(min = 2, max = 100) String orgName,
    @NotNull @DecimalMin("0.00") @Digits(integer = 9, fraction = 2) BigDecimal totalIncome,
    @NotNull @Min(0) @Max(20) Integer noOfCards,
    @NotNull @Valid AddressRequest address,
    @NotNull @Valid @ValidDocNumber DocumentRequest document) {}
```

## 5. Credit score design (FR-CRS, BR-SCORE)

**[Decision]** The rules are an ordered list of functions. The first one that returns a value wins (D-01). The bureau check is its own step, so `scoreSource` comes out naturally.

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
        ScoreRule.when(in -> in.noOfCards() >= 2, 300),
        ScoreRule.when(in -> in.annualIncome().compareTo(HIGH) > 0, 500),
        ScoreRule.when(in -> in.annualIncome().compareTo(LOW) >= 0, 150),   // 50k..200k inclusive (D-02)
        ScoreRule.when(in -> true, 50));

    int calculate(ScoringInput in) {
        return RULES.stream().map(r -> r.apply(in)).flatMap(Optional::stream)
                    .findFirst().orElseThrow();   // the last rule always matches
    }
}
```

`CreditScoreService.score(customerId)`:

```java
return Optional.ofNullable(customer.getCibilScore())
        .map(s -> new ScoreResult(id, s, ScoreSource.BUREAU))
        .orElseGet(() -> persist(customer, calculator.calculate(toInput(customer))));
```

`persist` sets `cibilScore`, `scoreSource = CALCULATED` and `applicationStatus = SCORED`. Running it again finds the stored score and returns it with the stored `scoreSource`, so the call is idempotent (FR-CRS-04). **[Decision]** The stored `score_source` column is returned as-is, so a calculated score is not reported as `BUREAU` the second time.

## 6. Card allocation design (FR-CARD, BR-ALLOC)

```java
enum CardType {
    PLATINUM(500, 40_000, "5"), GOLD(300, 20_000, "4"), VISA(150, 10_000, "4");
    final int minScore; final int limit; final String binPrefix;
}

@Component
class CardTierPolicy {
    private final NavigableMap<Integer, CardType> bands = Arrays.stream(CardType.values())
        .collect(Collectors.toMap(c -> c.minScore, Function.identity(),
                                  (a, b) -> a, TreeMap::new));

    Optional<CardType> tierFor(int score) {                 // D-03 banding
        return Optional.ofNullable(bands.floorEntry(score)).map(Map.Entry::getValue);
    }
}
```

Results are a sealed type:

```java
sealed interface AllocationResult permits Issued, DocumentsRequired {}
record Issued(CreditCard card) implements AllocationResult {}
record DocumentsRequired(long customerId) implements AllocationResult {}
```

### 6.1 Card number generation

- 16 digits: a 6-digit BIN (prefix per `CardType` plus a fixed Z Bank issuer range, configured in `zbank.card.bin.*`), 9 random digits from `SecureRandom`, and 1 Luhn check digit.
- Uniqueness: generate → compute the HMAC → check `existsByCardNumberHash`. Retry up to 5 times, then fail with `INTERNAL_ERROR`. The unique constraint is the final guard.
- `Luhn` is a static, pure utility (`IntStream` over the digits). It is reused by `@LuhnValid`.
- Expiry: `YearMonth.now(clock).plusYears(3)` → `"2029-12"`.

### 6.2 First-time PIN

- 6 digits: `String.format("%06d", secureRandom.nextInt(1_000_000))`. Trivial PINs (§7.2) are rejected and generated again.
- Stored only as `BCryptPasswordEncoder(12)`; `pin_status = PIN_GENERATED`.
- `AuditService.record(card, PIN_GENERATED, "SYSTEM")` writes the event **"PIN GENERATED"** (FR-CARD-04).
- The plain PIN and card number go only to `CardDeliveryPort.deliver(CardSecrets)`. `CardSecrets` is a record whose `toString()` is masked. The references are dropped after the call.

## 7. First-time login and change PIN (FR-PIN)

### 7.1 Credential verification (shared by login and change-pin)

```
verify(cardNumber, firstTimePin, documentRef):
  card  = repo.findByCardNumberHash(hmac(cardNumber))                 → else fail()
  if card.status == BLOCKED                                           → 423 CARD_LOCKED
  if card.pinStatus == PIN_CHANGED                                    → 409 PIN_ALREADY_CHANGED
  docOk = documentRef matches card.customer.document
          (documentNumber: hmac(docType, number) equals the stored hash; documentId: equal ids)
  pinOk = bcrypt.matches(firstTimePin, card.pinHash)
  if !(docOk && pinOk) → lockoutPolicy.registerFailure(card); audit PIN_FAILED; fail()
  else                 → card.failedAttempts = 0
fail(): 401 INVALID_CREDENTIALS (one generic message)
```

- If the card is not found, the service still runs one dummy BCrypt check, so the response time is the same as for a wrong PIN and does not reveal whether a card exists.
- `LockoutPolicy`: `failedAttempts + 1 >= 3` → `card_status = BLOCKED` and audit `CARD_BLOCKED` (D-10). The failure counter must still be saved after the 401, so it runs in its own `REQUIRES_NEW` transaction. Otherwise the rollback would undo it.
- **[Decision]** The checks run in a fixed order: blocked first, then PIN already changed, then credentials. A locked card never reveals whether the credentials were right.

### 7.2 Change PIN

```java
@Transactional
public ChangePinResult changePin(ChangePinRequest r) {
    CreditCard card = credentials.verify(r.cardNumber(), r.firstTimePin(), r.documentRef());
    pinPolicy.validateNew(r.firstTimePin(), r.newPin());       // throws VALIDATION_FAILED (field newPin)
    card.changePin(encoder.encode(r.newPin()));                 // pinStatus=PIN_CHANGED, status=ACTIVE
    audit.record(card, PIN_CHANGED, "CUSTOMER");
    return new ChangePinResult(card.getId(), card.getPinStatus(), card.getCardStatus());
}
```

`PinPolicy.validateNew` is a list of `Predicate<String>` checks, each paired with a message:

| Check | Message |
| --- | --- |
| `newPin.equals(firstTimePin)` | "New PIN must differ from the first-time PIN" |
| all digits the same (`chars().distinct().count() == 1`) | "PIN must not repeat one digit" |
| a run going up or down (`IntStream.range` over neighbouring digits, difference ±1) | "PIN must not be a sequence" |

`newPin == confirmNewPin` is checked earlier by `@FieldsMatch`.

### 7.3 Audit events

| Event type | Written when | Actor |
| --- | --- | --- |
| `PIN_GENERATED` ("PIN GENERATED") | Card allocated | SYSTEM |
| `PIN_FAILED` | Wrong credentials on login or change-pin | CUSTOMER |
| `CARD_BLOCKED` | 3rd failure in a row | SYSTEM |
| `PIN_CHANGED` ("PIN CHANGED") | PIN changed successfully | CUSTOMER |

Audit rows never contain a PIN, a full card number or a document number.

## 8. Security design

| Threat / need | Control |
| --- | --- |
| PIN disclosure | BCrypt (cost 12). Never logged or returned. `CardSecrets.toString()` is masked. |
| Card number disclosure | AES-256-GCM encrypted at rest (random 12-byte IV per value, stored with the ciphertext). The responses carry only `last4`. |
| Lookup without decrypting | `HMAC-SHA256(key, cardNumber)` → `card_number_hash` (unique, indexed). The same is done for the document number. |
| Key handling | `zbank.crypto.aes-key` and `zbank.crypto.hmac-key` come from environment variables. The `dev` profile has fixed, clearly marked demo keys. Startup fails if a key is missing or shorter than 32 bytes. |
| Brute force on the PIN | Lockout after 3 failures (§7.1). **[Open]** Rate limiting per IP (Bucket4j) is listed as future work. |
| Card enumeration | One generic 401 and a constant-time dummy check |
| Injection | JPA parameter binding only. Bean Validation patterns allow only safe characters. |
| PII in logs | Masking in `Masking` (card `XXXX-XXXX-XXXX-1234`, document `XXXX4567`). No request-body logging. `@ToString.Exclude` / custom `toString` on entities. A unit test scans the captured logs (`OutputCaptureExtension`) for the full card number. |
| Error leakage | `GlobalExceptionHandler` returns the error envelope. Unexpected exceptions are logged with the traceId and the client sees a generic 500. |
| H2 console | Enabled only in `dev` (`spring.h2.console.enabled=true` in `application-dev.yml`) |
| API authentication | **[Assumption]** Out of hackathon scope. Spring Security is on the classpath only for `PasswordEncoder`, and all endpoints are `permitAll`. JWT/OAuth2 is a future extension. |
| Delivery stub leak | `DevFileCardDelivery` is `@Profile("dev")`. `StartupGuard` fails startup if that bean is present while the `prod` profile is active. |

## 9. Error handling

`BusinessException(ErrorCode code, HttpStatus status, String message)` has subclasses `CustomerNotFoundException`, `DuplicateApplicationException`, `ScoreNotAvailableException`, `CardAlreadyIssuedException`, `InvalidCredentialsException`, `PinAlreadyChangedException`, `CardLockedException` and `InvalidCustomerDataException`.

`@RestControllerAdvice GlobalExceptionHandler`:

| Exception | HTTP | errorCode |
| --- | --- | --- |
| `MethodArgumentNotValidException`, `ConstraintViolationException`, `PinPolicyViolation` | 400 | `VALIDATION_FAILED` (all field errors, values for sensitive fields left out) |
| `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException` | 400 | `MALFORMED_REQUEST` |
| `BusinessException` | from the exception | from the exception |
| `DataIntegrityViolationException` (unique doc / card hash) | 409 | `DUPLICATE_APPLICATION` (a safety net for the race between check and insert) |
| `ObjectOptimisticLockingFailureException` | 409 | `CONCURRENT_UPDATE` **[Decision]** |
| `Exception` | 500 | `INTERNAL_ERROR` |

The handler builds `ErrorResponse` (a record) and fills `traceId` from the MDC value set by `TraceIdFilter`.

## 10. Test strategy (TDD)

**[Decision]** The work goes red → green → refactor, rule classes first. Every PRD acceptance criterion has at least one automated test.

| Level | Tooling | Scope |
| --- | --- | --- |
| Unit (pure) | JUnit 5, AssertJ, `@ParameterizedTest` + `@CsvSource` | `CreditScoreCalculator`, `CardTierPolicy`, `Luhn`, `PinPolicy`, `Masking`, `DocNumberValidator`, `AdultValidator` (fixed `Clock`) |
| Unit (service) | Mockito | `CustomerService`, `CreditScoreService`, `CardAllocationService` (mocked `CardNumberGenerator`/`PinGenerator`, so results are predictable), `PinService`, `LockoutPolicy` |
| Web slice | `@WebMvcTest` + MockMvc | Bean Validation → 400 envelope, status codes, JSON shape, `@JsonAlias` |
| Persistence slice | `@DataJpaTest` (H2) | Unique constraints, starting IDs, fetch joins (no N+1) |
| Integration / E2E | `@SpringBootTest(webEnvironment=RANDOM_PORT)` + `TestRestTemplate` | Full flow: apply → score → allocate → login → change PIN, using a test `CardDeliveryPort` that captures the secrets. Lockout flow. Concurrent allocation (2 threads → one 201, one 409). |
| Security checks | Unit and integration | No PAN or PIN in responses or in captured logs (AC-17). Same 401 for an unknown card and a wrong PIN. |
| Coverage | JaCoCo | ≥ 85% lines in `creditscore`, `card`, `auth`. The build fails below that. |

Key parameterised tables:

```
CreditScoreCalculatorTest (noOfCards, income, expected)
 3, 250000.00, 300 | 2, 10000.00, 300 | 1, 250000.00, 500 | 0, 200000.01, 500
 0, 200000.00, 150 | 1, 75000.00, 150 | 0, 50000.00, 150 | 0, 49999.99, 50 | 0, 0.00, 50

CardTierPolicyTest (score, expectedType|EMPTY)
 500,PLATINUM | 720,PLATINUM | 499,GOLD | 300,GOLD | 150,VISA | 149,EMPTY | 50,EMPTY | 0,EMPTY
```

### 10.1 Traceability (PRD → tests)

| PRD | Test class(es) |
| --- | --- |
| FR-APP-01..05, AC-01..04 | `CustomerControllerTest`, `CustomerServiceTest`, `AdultValidatorTest`, `DocNumberValidatorTest` |
| FR-APP-07 | `CustomerControllerTest#getCustomer*` |
| FR-CRS-01..06, AC-05..07 | `CreditScoreCalculatorTest`, `CreditScoreServiceTest`, `CreditScoreControllerTest` |
| FR-CARD-01..08, AC-08..11 | `CardTierPolicyTest`, `CardAllocationServiceTest`, `LuhnTest`, `CardControllerTest`, `CardAllocationConcurrencyIT` |
| FR-PIN-01..07, AC-12..16 | `PinServiceTest`, `PinPolicyTest`, `LockoutPolicyTest`, `AuthControllerTest` |
| NFR-01..04, AC-17 | `CryptoServiceTest`, `MaskingTest`, `SensitiveDataLeakIT` |
| Full journey | `CreditCardJourneyIT` |

## 11. Performance

- Every lookup uses an index (hash columns, foreign keys). There are no table scans on the hot paths.
- `GET /customers/{id}` uses `@EntityGraph(attributePaths={"address","document"})`, which is one query. `GET /cards` uses a DTO projection query.
- BCrypt cost 12 takes about 250 ms per check. That is acceptable for login and is the main cost there. **[Open]** If the NFR-05 p95 target is missed, lower the cost to 10.
- `SecureRandom` is a single bean; it is thread-safe. Hikari pool size 10 (default).
- **[Assumption]** No caching is needed at hackathon scale.

## 12. Configuration

```yaml
# application.yml (common)
spring:
  datasource.url: jdbc:h2:mem:zbank;DB_CLOSE_DELAY=-1
  jpa: { hibernate.ddl-auto: validate, open-in-view: false }
  jackson.deserialization.fail-on-unknown-properties: true
server.servlet.context-path: /api/v1
zbank:
  card: { bin-issuer: "1234", validity-years: 3 }
  security: { max-failed-attempts: 3, bcrypt-strength: 12 }
  crypto: { aes-key: ${ZBANK_AES_KEY}, hmac-key: ${ZBANK_HMAC_KEY} }
```

Profiles: `dev` (H2 console, demo keys, `DevFileCardDelivery`), `test` (fixed `Clock`, demo keys), `prod` (keys required, the startup guard is active).

Main Maven dependencies: `spring-boot-starter-web`, `-validation`, `-data-jpa`, `spring-security-crypto`, `com.h2database:h2`, `springdoc-openapi-starter-webmvc-ui`, `spring-boot-starter-test`, `jacoco-maven-plugin`. **[Decision]** No Lombok. Records and explicit entities keep the code plain Java 17.

## 13. Future work

- API authentication (OAuth2/JWT) and per-IP rate limiting on `/auth/*`.
- The workflow for additional documents and document verification (both out of scope).
- A real credit bureau integration behind a `CreditBureauPort`.
- Moving from H2 to PostgreSQL with Flyway migrations (the schema is already portable).
- Card and PIN delivery through a secure channel (HSM / PIN mailer).

## 14. Open items carried from the PRD

D-01, D-02, D-03, D-04, D-05, D-06, D-10, D-11 (PRD §11). None of them blocks the implementation: each has a default that is easy to change through a constant or a config property.
