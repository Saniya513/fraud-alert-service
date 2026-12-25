# Fraud Alert Service

[![CI](https://github.com/Saniya513/fraud-alert-service/actions/workflows/ci.yml/badge.svg)](https://github.com/Saniya513/fraud-alert-service/actions/workflows/ci.yml)

A Java and Spring Boot service that checks every money transfer **before** it happens and answers in milliseconds: **Allow** it, **Hold** it for a person to review, or **Reject** it, always with the reasons.

It is the fraud checker for my [Money Transfer Service](https://github.com/Saniya513/money-transfer-service), a C# banking app. The two are separate services in two languages, each with its own database, and they talk through one HTTP call. If this service is slow or down, the bank app falls back to its own built-in rules, so customers can always send money.

**Stack:** Java 25 · Spring Boot 4.2 · Spring Data JPA · PostgreSQL · Flyway · Spring Security · JUnit 5 · Mockito · Testcontainers · Docker · GitHub Actions

> All people, accounts and amounts are made up. No real bank is involved, and no keys or passwords are stored in this repository.

---

## How it fits together

```mermaid
flowchart LR
    subgraph bank["Money Transfer Service (C# / .NET)"]
        TS[TransferService] --> HC[HttpFraudChecker]
        HC -. timeout or error .-> CR[Built-in C# rules]
    end
    subgraph fraud["Fraud Alert Service (Java / Spring Boot)"]
        API[Controller + API key] --> ENG[RuleEngine: 6 rules]
        ENG --> JPA[Spring Data JPA]
    end
    HC -- "POST /api/v1/fraud-checks (2 s limit)" --> API
    API -- "Allow / Hold / Reject + reasons" --> HC
    JPA --> DB[(PostgreSQL<br/>own database)]
```

One check, step by step:

1. The bank app has passed its own balance and account checks but has not moved any money yet. It posts the transfer as JSON with an `X-Api-Key` header.
2. A Spring Security filter checks the key (constant-time comparison). A wrong or missing key gets `401`.
3. Bean Validation checks every field: amount above zero with at most two decimals, a three-letter currency, real timestamps. Bad input gets `400`.
4. If this transfer ID was already checked, the saved answer is returned. A retry never gets a different verdict.
5. One query loads the sending account's last 24 hours, so the rules never touch the database themselves.
6. All six rules run. The strictest action wins (Reject > Hold > Allow) and the points add up to a risk score, capped at 100.
7. The check, its reasons and (for Hold or Reject) an alert are saved in one database transaction, then the verdict is returned.
8. Later, when an admin approves or rejects a held transfer, the bank app reports the outcome. The alert closes, and reversed money stops counting toward the daily total.

## The rules

Each rule is one class implementing the `FraudRule` interface. Spring injects every rule into the `RuleEngine`, so a new rule is one new class plus its test (the Strategy pattern). The limits live in [`application.yml`](src/main/resources/application.yml), not in the code.

| Code | Fires when | Action | Points |
|---|---|---|---|
| `LARGE_AMOUNT` | $10,000 or more in one transfer | Hold | 40 |
| `RAPID_FIRE` | More than 5 transfers from one account in 10 minutes | Hold | 30 |
| `BIG_FIRST_PAYMENT` | First ever transfer to this receiver and $3,000 or more | Hold | 30 |
| `DAILY_LIMIT` | Would take today's total sent (Toronto time) over $25,000 | Reject | 100 |
| `JUST_UNDER_LIMIT` | Third transfer in 24 hours between $9,000 and $9,999.99 (splitting a sum to dodge the large amount check) | Hold | 35 |
| `NEW_ACCOUNT_BIG_SEND` | Sending account under 7 days old and $2,000 or more | Hold | 25 |

The C# fallback in the bank app has only the first four, so this service is the smarter checker and the C# rules are the safety net.

## The contract

This JSON is the only thing the two projects share. Example files live in [`src/test/resources/contract`](src/test/resources/contract), and a test checks that the service answers the example request with exactly the example response's fields.

```http
POST /api/v1/fraud-checks
X-Api-Key: <shared key>
X-Correlation-Id: <transfer id>
Content-Type: application/json

{
  "transferId": "0194a3b2-7c41-7d2e-9b11-5f3c2a8e4d10",
  "fromAccountId": "0194a3a0-1111-7000-8000-000000000001",
  "toAccountId": "0194a3a0-2222-7000-8000-000000000002",
  "senderUserId": "0194a39f-3333-7000-8000-000000000003",
  "amount": 4250.00,
  "currency": "CAD",
  "requestedAt": "2027-02-03T14:05:09Z",
  "fromAccountOpenedAt": "2027-01-30T10:00:00Z"
}
```

```json
{
  "transferId": "0194a3b2-7c41-7d2e-9b11-5f3c2a8e4d10",
  "decision": "Hold",
  "riskScore": 55,
  "reasons": [
    { "code": "BIG_FIRST_PAYMENT", "message": "First transfer to this receiver and $3,000.00 or more" },
    { "code": "NEW_ACCOUNT_BIG_SEND", "message": "Sending account is 4 days old" }
  ],
  "ruleSetVersion": "2027.1",
  "checkedAt": "2027-02-03T14:05:09.084Z"
}
```

Amounts are read straight into `BigDecimal`, never `double`. The transfer ID is also the idempotency key: the same ID with the same details returns the saved answer, and the same ID with different details gets `409 Conflict`.

## API

Swagger UI is at **`/swagger-ui.html`** when the service is running. Every error uses the standard [Problem Details](https://www.rfc-editor.org/rfc/rfc9457) shape.

| Method | Endpoint | What it does |
|---|---|---|
| POST | `/api/v1/fraud-checks` | Judge one transfer |
| GET | `/api/v1/fraud-checks/{transferId}` | The saved verdict and reasons |
| POST | `/api/v1/fraud-checks/{transferId}/outcome` | `{"status": "Completed" \| "Reversed", "decidedAt": "…"}` closes the alert |
| GET | `/api/v1/alerts?status=Open&page=0&size=20` | Alerts, riskiest first |
| GET | `/api/v1/rules` | Active rules, limits and rule set version |
| GET | `/actuator/health` | Service and database health (no key needed) |

## Database

Three tables, created by [Flyway](src/main/resources/db/migration). This service never reads the bank app's database: it keeps its own record of every transfer it judged, which is all the history rules need.

| Table | Purpose |
|---|---|
| `fraud_checks` | One row per transfer. `transfer_id` is unique, which is what makes retries safe, even when two identical requests race. |
| `check_reasons` | One row per rule that fired, in words a reviewer can read. |
| `alerts` | Opened for every Hold or Reject, closed when the outcome arrives. |

## Running it

You need Docker. Copy the example settings and start the service with its database:

```bash
cp .env.example .env        # then change both values
docker compose up --build
```

Then open http://localhost:8081/swagger-ui.html, click **Authorize**, and paste your `FRAUD_API_KEY`. To try some sample transfers:

```bash
FRAUD_API_KEY=<your key> ./scripts/demo.sh
```

### Running both projects together

Clone both repos side by side (`money-transfer-service/` and `fraud-alert-service/`), add `JWT_SIGNING_KEY` (32+ characters) to this repo's `.env`, then:

```bash
docker compose -f docker-compose.full.yml up --build
```

The bank app is at http://localhost:8080 and already points at this service. Sign in as a demo customer and send $2,500 from a brand new account: it is held with the reason `NEW_ACCOUNT_BIG_SEND`, a rule only this service has. Stop this service and send again, and the bank app's C# rules answer instead.

### Without Docker

Java 25 and a PostgreSQL database are needed:

```bash
export DATABASE_URL=jdbc:postgresql://localhost:5432/fraud_alert DATABASE_USERNAME=fraud DATABASE_PASSWORD=<password>
export FRAUD_API_KEY=<at least 16 characters>
./mvnw spring-boot:run
```

## Tests

```bash
./mvnw verify
```

72 JUnit tests. Docker must be running, because the integration tests start a real PostgreSQL with Testcontainers.

- **Rules (unit tests):** every rule at its edges with `@ParameterizedTest` ($9,999.99 allows, $10,000.00 holds), time zones for the daily limit, and the engine (strictest action wins, score capped at 100), with Mockito for fake rules.
- **API (MockMvc):** missing or wrong key gets 401, bad input gets 400 naming the field, the contract example round-trips, C# style timestamps parse.
- **Real database:** six quick transfers hold the sixth, a reversed transfer frees room under the daily limit, alerts open and close, and the same transfer ID sent 10 times at once is saved exactly once.
- **Speed:** a check averages well under 100 ms, far inside the bank app's 2 second limit.

GitHub Actions runs all of them, and builds the Docker image, on every push.

## Design decisions

- **Why a separate service?** Fraud rules change often and usually belong to a different team. A separate service can be changed, deployed and scaled without touching the code that moves money.
- **What if it's down?** The bank app waits at most 2 seconds, then its own C# rules decide. No transfer goes unchecked, and customers aren't blocked.
- **Why its own database?** Sharing a database couples two services. Owning its data means either side can change its tables freely.
- **Why hold instead of reject?** Blocking good customers costs trust. A hold lets a person check, which is how real fraud teams work. Only the hard daily limit rejects.
- **How are time rules tested?** Rules judge time from the transfer's own timestamp, and the service gets the current time from an injected `Clock`, so tests give the same result every run.
- **Known limit:** two different transfers from the same account arriving at the very same moment are judged in parallel, so a rapid fire count can be off by one. For a fraud signal that is acceptable; the money-safety guarantees live in the bank app's database transactions.

## Project structure

```
src/main/java/io/github/saniya513/fraudalert/
├── api/        REST controllers, request/response records, error handling
├── rules/      FraudRule interface, the six rules, RuleEngine, settings
├── service/    FraudCheckService (idempotent checks, outcomes), AlertService
├── domain/     JPA entities and repositories
├── security/   API key filter, security config, correlation IDs for logs
└── config/     Clock and OpenAPI setup
```

## About

Designed and developed by Saniya as a portfolio project for banking and backend developer roles. AI tools were used for help during development.
