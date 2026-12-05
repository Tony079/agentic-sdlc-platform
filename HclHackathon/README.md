# HCL Hackathon — Z Bank Credit Card Application

This folder holds the design documents for the HCL Hackathon use case "Credit Card Application". There is no code yet. The target stack is **Spring Boot 3, Java 17 and H2**.

## Reading order

| # | Document | What it covers |
| --- | --- | --- |
| 1 | [docs/PRD-v0.1.md](docs/PRD-v0.1.md) | Product requirements: user stories, functional requirements, business rules, validations, acceptance criteria, and the open decisions |
| 2 | [docs/API-Contract-v1.1.md](docs/API-Contract-v1.1.md) | The 8 REST endpoints with requests, responses, errors and field validation |
| 3 | [docs/openapi.yaml](docs/openapi.yaml) | The same contract as OpenAPI 3.0 (machine-readable) |
| 4 | [docs/TDD-v0.1.md](docs/TDD-v0.1.md) | Technical design: architecture, data model, algorithms, security, error handling, test strategy |

## Source inputs

- *HCL Hackathon Use Case Slides* (PDF, 2 pages): four user stories (apply, credit rating, activate card, first-time login) and the review criteria.
- *API Contract for Customer Application* (Pages document): 8 endpoints with sample payloads. Version 1.1 in this folder keeps every endpoint and field. It adds an error model and validation rules, and it lists every change in a changelog.

## Labels

**[Fact]**: stated in the source inputs. **[Assumption]**: believed, not confirmed. **[Decision]**: the default this design uses. **[Open]**: needs confirmation from the hackathon owners.
