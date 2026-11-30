# ExpenseFlow

A functional Java 21 personal finance REST backend for a final-year placement portfolio. Record income and expenses, organize personal categories, set monthly budgets, and understand spending without cloud services.

## Features

- Register/login with BCrypt and 15-minute signed JWTs; all finance APIs are user scoped.
- Transaction CRUD, literal description search, inclusive date and amount filters, whitelisted sorting and pagination.
- Personal income/expense categories with case-insensitive uniqueness and safe deletion rules.
- Monthly expense budgets: BELOW_LIMIT (<80%), NEAR_LIMIT (80% through 100%), EXCEEDED (>100%). Overspending is accepted and reported.
- SQL-backed monthly summary, category breakdown, top expenses, and all twelve monthly trend entries.
- Filtered CSV downloads with quoting, precise decimal amounts and formula neutralization.
- Flyway migrations, database constraints, OpenAPI, Actuator health, and PostgreSQL Testcontainers tests.

## Stack and architecture

Java 21, Maven wrapper 3.9.11, Spring Boot 3.5.16, Spring MVC, Data JPA/Hibernate, Security OAuth2 Resource Server/Jose, Bean Validation, Actuator, PostgreSQL 17, Flyway, springdoc 2.8.17, JUnit 5, Mockito, MockMvc and Testcontainers. Constructor injection and Java records keep the code approachable; no Lombok or extra service interfaces.

`Controller → Service → Repository → PostgreSQL`. Controllers validate DTOs; services enforce ownership/business rules and transaction boundaries; repositories perform parameterized queries. Responses never serialize entities.

Spring Boot 3.5.16 is the latest publicly available 3.x release verified from Maven Central for this build. The 3.5 line has ended public support; a maintained major-version upgrade is future work before public deployment. References: [official release](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/), [springdoc compatibility](https://springdoc.org/).

## Run locally (Windows PowerShell 7)

Install a **JDK 21** and Docker Desktop. Set `JAVA_HOME` to JDK 21 (the build deliberately rejects other Java majors) and put its `bin` on PATH. Open a terminal in this repository:

```powershell
.\scripts\dev.ps1
```

The script creates `.env` with random local credentials if absent, loads its allowed configuration values, starts PostgreSQL with a health check, and runs the app via the Maven wrapper. Maven itself need not be installed. First run requires internet for Maven artifacts and the PostgreSQL image. Stop the app with Ctrl+C; stop the database with `docker compose down`. The named volume retains data; do not remove it unless you intend to erase local records.

To prepare configuration only: `.\scripts\dev.ps1 -SetupOnly`. A sample `.env.example` lists the settings; its placeholders cannot start a working app. Changing PostgreSQL credentials in `.env` does not change an already-initialized database volume.

## Linux/macOS or manual setup

```bash
cp .env.example .env
# Edit DB_PASSWORD and JWT_SECRET. Generate the secret: openssl rand -base64 48
set -a
. ./.env
set +a
docker compose up -d --wait
chmod +x mvnw
./mvnw spring-boot:run
```

Use simple unquoted values without whitespace in `.env` for compatibility with both setup methods. Spring Boot does not automatically read `.env`; export the variables or use the provided script. Flyway creates the schema at startup; Hibernate validates it rather than modifying it. No seed users or shared categories are inserted.

| Variable | Meaning | Default |
|---|---|---|
| DB_URL | PostgreSQL JDBC URL | jdbc:postgresql://localhost:5432/expenseflow |
| DB_USERNAME | DB role | expenseflow |
| DB_PASSWORD | DB password | Required |
| DB_NAME / DB_PORT | Compose database / host port | expenseflow / 5432 |
| JWT_SECRET | Base64 encoding of at least 32 random bytes | Required |
| JWT_TTL_SECONDS | Access token lifetime, 60..3600 seconds | 900 |
| SWAGGER_ENABLED | Enable Swagger UI and JSON spec | false |

If DB_NAME or DB_PORT changes, update DB_URL accordingly. Keep `.env` private; it is ignored by Git. Never reuse development credentials for deployment.

App: `http://localhost:8080`. Health: `GET /actuator/health`. With `SWAGGER_ENABLED=true`, open [Swagger UI](http://localhost:8080/swagger-ui/index.html) or [OpenAPI JSON](http://localhost:8080/v3/api-docs). Register, copy `accessToken`, click **Authorize**, and paste the token. Tokens expire; login again to get another.

## Quick API example

```bash
curl -X POST http://localhost:8080/api/auth/register -H 'Content-Type: application/json' \
  -d '{"name":"Student","email":"student@example.com","password":"Password123!"}'
# Set TOKEN to the returned accessToken, then create your own category:
curl -X POST http://localhost:8080/api/categories -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"name":"Food","type":"EXPENSE"}'
curl -X POST http://localhost:8080/api/transactions -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"categoryId":1,"description":"Lunch","amount":250.50,"type":"EXPENSE","transactionDate":"2026-11-15"}'
curl 'http://localhost:8080/api/dashboard/summary?month=11&year=2026' -H "Authorization: Bearer $TOKEN"
```

Substitute the actual returned category ID. See [API guide](docs/API_GUIDE.md) for every endpoint, examples, validation, and CSV download.

## Test and build

```powershell
.\mvnw.cmd test          # Unit + MVC tests; Docker unnecessary
.\mvnw.cmd verify        # Also PostgreSQL Testcontainers integration tests; Docker must run
java -jar .\target\expenseflow-1.0.0.jar  # Requires exported DB/JWT configuration
```

On Unix use `./mvnw`. Integration tests use an isolated PostgreSQL container and do not require `.env` or affect your development database. Missing Docker **fails** integration verification, rather than silently skipping it. See [actual verification](docs/VERIFICATION.md) and [testing guide](docs/TESTING.md).

## Study order

1. [Interview guide](docs/INTERVIEW_GUIDE.md): 30/60-second explanations and 35 technical Q&As.
2. [API guide](docs/API_GUIDE.md), then `TransactionController` and request records.
3. `TransactionService`, `CategoryService`, `BudgetService`, `Money` and their tests.
4. [Database design](docs/DATABASE_DESIGN.md), Flyway SQL and repository aggregate queries.
5. [Architecture](docs/ARCHITECTURE.md), security configuration and `ExpenseFlowIT`.

## Scope and limitations

Backend only. One implicit currency chosen by the user; no currency conversion, transfers, recurring transactions, shared accounts, refresh tokens, password reset or email verification. Registration accepts printable ASCII passwords of 10..72 characters to respect BCrypt's byte limit; use HTTPS for deployment. No rate limiting is implemented. Budget amounts are warnings, not spending locks. Future dates are allowed for planned entries, and historical entries are included by their transaction date. Amounts have up to 17 integer digits and two decimals. Dates use ISO local dates; audit timestamps are UTC instants. Category types are immutable; create a new category to change type. Concurrent updates use last committed write semantics; optimistic locking is future work. Category/budget list APIs are unpaged for personal-account scope. Substring searches may scan a user's history; no performance benchmark is claimed. CSV export holds a repeatable-read snapshot while it streams; very large exports need job-based generation and time limits. This is a portfolio backend with tested behavior, not a claim of production readiness.
