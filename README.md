# Fraud Alert Service

[![CI](https://github.com/Saniya513/fraud-alert-service/actions/workflows/ci.yml/badge.svg)](https://github.com/Saniya513/fraud-alert-service/actions/workflows/ci.yml)

**Live API docs:** https://fraud-alert-service.onrender.com/swagger-ui.html. The live [Money Transfer Service](https://money-transfer-service-krca.onrender.com) calls it for every transfer. Calls need an API key, so the docs page is the part anyone can open. It's on a free plan, so the first load can take about a minute.

A Spring Boot service that checks a money transfer before it goes through and answers Allow, Hold or Reject, with the reasons.

It's the fraud checker for my [Money Transfer Service](https://github.com/Saniya513/money-transfer-service) (C#). Each service has its own database and they talk over one HTTP call. If this one is slow or down, the C# app falls back to its own rules.

Stack: Java 25, Spring Boot 4.2, Spring Data JPA, PostgreSQL, Flyway, Spring Security, JUnit 5, Mockito, Testcontainers, Docker, GitHub Actions.

All accounts and amounts are made up.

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

For each check:

1. The API key is checked by a Spring Security filter (401 if wrong), and the body by Bean Validation (400 if bad).
2. If the transfer ID was already checked, the saved verdict comes back.
3. One query loads the sending account's last 24 hours, and all six rules run on that.
4. The strictest action wins and the points add up to a risk score (max 100).
5. The check, its reasons and an alert (for Hold or Reject) are saved in one transaction.
6. Later the C# app reports the outcome, which closes the alert. Reversed transfers stop counting toward the daily total.

## The rules

Each rule is a class implementing `FraudRule`, and Spring injects all of them into `RuleEngine`. Limits are in [`application.yml`](src/main/resources/application.yml).

| Code | Fires when | Action | Points |
|---|---|---|---|
| `LARGE_AMOUNT` | $10,000 or more in one transfer | Hold | 40 |
| `RAPID_FIRE` | More than 5 transfers from one account in 10 minutes | Hold | 30 |
| `BIG_FIRST_PAYMENT` | First ever transfer to this receiver and $3,000 or more | Hold | 30 |
| `DAILY_LIMIT` | Would take today's total sent (Toronto time) over $25,000 | Reject | 100 |
| `JUST_UNDER_LIMIT` | Third transfer in 24 hours between $9,000 and $9,999.99 (splitting a sum to dodge the large amount check) | Hold | 35 |
| `NEW_ACCOUNT_BIG_SEND` | Sending account under 7 days old and $2,000 or more | Hold | 25 |

The C# fallback only has the first four.

## The contract

This is the only thing the two projects share. The example files are in [`src/test/resources/contract`](src/test/resources/contract) and a test checks the service still matches them.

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

Amounts are `BigDecimal`. The transfer ID doubles as the idempotency key: same ID and same details returns the saved answer, same ID with different details is a 409.

## API

Swagger UI is at `/swagger-ui.html`. Errors use [Problem Details](https://www.rfc-editor.org/rfc/rfc9457).

| Method | Endpoint | What it does |
|---|---|---|
| POST | `/api/v1/fraud-checks` | Judge one transfer |
| GET | `/api/v1/fraud-checks/{transferId}` | The saved verdict and reasons |
| POST | `/api/v1/fraud-checks/{transferId}/outcome` | `{"status": "Completed" \| "Reversed", "decidedAt": "…"}` closes the alert |
| GET | `/api/v1/alerts?status=Open&page=0&size=20` | Alerts, riskiest first |
| GET | `/api/v1/rules` | Active rules, limits and rule set version |
| GET | `/actuator/health` | Service and database health (no key needed) |

## Database

Three tables, created by [Flyway](src/main/resources/db/migration). The history rules only use this service's own records, never the C# app's database.

| Table | Purpose |
|---|---|
| `fraud_checks` | One row per transfer. `transfer_id` is unique, so two identical requests racing still save one row. |
| `check_reasons` | One row per rule that fired. |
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

The C# app is at http://localhost:8080 and already points at this service. Sending $2,500 from a new account gets held with `NEW_ACCOUNT_BIG_SEND`, which only this service has. Stop this service and the C# rules answer instead.

### Without Docker

Java 25 and a PostgreSQL database are needed:

```bash
export DATABASE_URL=jdbc:postgresql://localhost:5432/fraud_alert DATABASE_USERNAME=fraud DATABASE_PASSWORD=<password>
export FRAUD_API_KEY=<at least 16 characters>
./mvnw spring-boot:run
```

### Online (free)

`render.yaml` runs it on Render's free plan with the database on Neon's free plan:

1. On https://neon.com, create a project `fraud-alert` with a database `fraud_alert`. Under **Connect**, turn connection pooling off and note the host, role and password.
2. On https://render.com, **New → Blueprint**, pick this repo, and fill in:
   - `DATABASE_URL`: `jdbc:postgresql://<host>/fraud_alert?sslmode=require`
   - `DATABASE_USERNAME` and `DATABASE_PASSWORD`: the Neon role and password
   - `FRAUD_API_KEY`: a long random value, also given to the Money Transfer app
3. Check `https://<your-service>.onrender.com/actuator/health`.

The free service sleeps after 15 minutes without visits. When it's asleep, the Money Transfer app's 2 second timeout runs out and its own rules decide, which is the fallback working as designed.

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

## Notes

- A separate service with its own database, so the rules can change and deploy without touching the code that moves money.
- Rules use the transfer's own timestamp and an injected `Clock`, so time-based tests are repeatable.
- Known limit: two different transfers from the same account arriving at the same instant are judged in parallel, so the rapid-fire count can be off by one. The balance safety lives in the C# app's transactions, so I left it.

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

---

Built by Saniya. AI coding tools helped during development.
