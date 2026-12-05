# HCL Hackathon — Z Bank Credit Card Application

Design documents for the HCL Hackathon use case "Credit Card Application". There is no code yet. The target is **one Spring Boot 3 application (Java 17) with an H2 database**.

## Reading order

| # | Document | What it covers |
| --- | --- | --- |
| 1 | [docs/PRD-v0.2.md](docs/PRD-v0.2.md) | Requirements: user stories, users and roles, business rules, validation, acceptance criteria, decisions on gaps, alignment with the master data schema |
| 2 | [docs/API-Contract-v1.2.md](docs/API-Contract-v1.2.md) | The 8 contract endpoints plus register/token, requests, responses, errors |
| 3 | [docs/openapi.yaml](docs/openapi.yaml) | The same contract as OpenAPI 3.0 |
| 4 | [docs/TDD-v0.2.md](docs/TDD-v0.2.md) | Technical design: packages, H2 data model, algorithms, security, errors, tests, build/run |
| 5 | [docs/HACKATHON-PLAN.md](docs/HACKATHON-PLAN.md) | Half-day plan for 4 people: scope cut, owners, timeline, demo script, team conventions |

Older versions (`PRD-v0.1`, `TDD-v0.1`, `API-Contract-v1.1`) are kept for history and marked as superseded.

## Source inputs

- *HCL Hackathon Use Case Slides* (PDF): four user stories and the review criteria.
- *API Contract for Customer Application* (Pages): 8 endpoints with sample payloads.
- *Customer Master Data Schema* (Numbers): tables Users, Customer, Address, Document, CardDetails, and an endpoint→table map.

## How the design covers the role's key responsibilities

| Responsibility | Where in the design |
| --- | --- |
| Robust, scalable Java / Spring Boot | One Spring Boot 3 app with feature packages and no session state (JWT) — TDD §2, §9 |
| Microservices | **Not in scope by decision.** Packages only talk through services and could be split later (TDD §2, ArchUnit check) |
| RESTful APIs + third-party integration | Contract v1.2 + OpenAPI. (P1) credit bureau client with timeout, retry, circuit breaker, fallback — TDD §5.3 |
| Cross-functional work | OpenAPI/Swagger for frontend and QA, Postman journey, CORS — TDD §11 |
| System design and decisions | Decision log D-01 … D-20 (PRD §11), TDD |
| Performance, scalability, reliability | Indexes, no N+1, locking for concurrent allocation, resilience on the bureau call — TDD §3, §9 |
| Clean, maintainable code | Functional rule classes, records, team conventions — TDD §5–6, HACKATHON-PLAN §5 |
| Code reviews and mentoring | PR review checklist, ownership per package — HACKATHON-PLAN §2, §5 |
| CI/CD | (P1) GitHub Actions: build, tests, JaCoCo gate — TDD §11 |
| Troubleshooting in production | Correlation id in logs, errors and audit; Actuator health and metrics — TDD §10 |

## Run (once built)

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

Swagger UI: `http://localhost:8080/api/v1/swagger-ui.html`. H2 console (dev only): `http://localhost:8080/api/v1/h2-console`.

## Labels

**[Fact]**: stated in the source inputs. **[Assumption]**: believed, not confirmed. **[Decision]**: the default this design uses. **[Open]**: needs confirmation from the hackathon owners.
