# ExpenseFlow interview guide

Use this as a learning guide for an Associate Software Engineer interview, including H&R Block. It is not a statement about that company's interview process. Read and run the code before presenting it; describe the project as a portfolio implementation and be clear about your own contribution and any assistance used.

## What problem does it solve?

People record payments in different places and struggle to see where their money goes. ExpenseFlow stores income and expenses in personal categories, compares monthly spending with budgets and exposes summaries through secure REST APIs. It is a backend; Swagger/curl demonstrate it without a frontend.

## A 30-second introduction

“ExpenseFlow is a Java 21 and Spring Boot backend for personal expense and budget tracking. Users register, log in with JWT authentication and manage their own income, expenses and categories. It calculates monthly spending, savings and budget warnings from PostgreSQL data. I can demonstrate its APIs, ownership checks, database constraints and automated tests.”

## A 60-second introduction

“ExpenseFlow helps a user understand monthly spending and overspending. It is a layered monolith using Spring MVC controllers, service-layer business rules and Spring Data JPA repositories with PostgreSQL. A signed, short-lived JWT identifies the user, and every financial query is scoped to that identity. Transactions use BigDecimal, categories must belong to the user and match the transaction type, and budgets are limited to expense categories. Monthly reports use SQL aggregation instead of loading the full history. Budget status is recalculated from transactions, so editing or deleting an expense changes the next summary automatically. Flyway owns schema migrations. Tests cover money calculations, validation, HTTP behavior and real PostgreSQL workflows, including cross-user denial and rollback. The project also provides CSV export, Swagger documentation and a local Docker setup.”

Adapt the wording to what you understand. Do not claim scale, deployment, load testing or production operation that you have not performed.

## Technology map

| Technology | Role in this repository |
|---|---|
| Java 21 | Typed domain/service code, records, collections, BigDecimal, date/time API |
| Maven + wrapper | Dependency resolution, Java 21 enforcement, build and test lifecycle |
| Spring Boot 3.5.16 | Application startup, configuration and integrated framework defaults |
| Spring MVC / Web | HTTP routes, request binding and JSON responses |
| Spring Validation | Declarative request constraints |
| Spring Security / OAuth2 Resource Server / Jose | Stateless Bearer token validation and JWT signing |
| BCrypt | One-way salted password hashing, cost 12 |
| Spring Data JPA | Repository implementation, paging and specifications |
| Hibernate | Entity mapping, SQL generation, dirty tracking and flush |
| PostgreSQL 17 | Durable relational data, constraints, indexes and aggregation |
| Flyway | Ordered, versioned SQL migrations |
| Actuator | Minimal health endpoint |
| springdoc / OpenAPI | Interactive Swagger UI and machine-readable API contract |
| JUnit 5 / Mockito | Assertions, parameterized tests and isolated service behavior |
| MockMvc / Spring Boot Test | HTTP/security tests in the Spring application context |
| Testcontainers | Disposable real PostgreSQL for integration tests |
| Docker Compose / Git | Local database setup and source version control |

## Walk through one transaction

Start in `TransactionController.create`: DTO validation runs before the service. The controller supplies the authenticated ID via `CurrentUser`. `TransactionService.create` opens a transaction, checks money precision and loads the category using `(categoryId,userId)`. A mismatched type causes 400; a missing or foreign category causes 404. Only after checks does it fill a `FinancialTransaction`, persist/flush it, and map it to a response DTO. Commit completes the write; failures roll it back. PostgreSQL independently enforces the owner/type FK and positive amount. A later dashboard request uses SQL SUM, not a Java running balance.

## 35 realistic technical questions and answers

### 1. Why Java?

Java has strong typing, mature database/web tooling and an exact decimal type. Java 21 is the requested LTS target. Records reduce DTO boilerplate, while conventional classes make entity mutation understandable. The project does not need preview features.

### 2. Why Spring Boot?

It assembles Spring MVC, validation, security and persistence with consistent configuration and embedded Tomcat. Auto-configuration reduces setup work, but the application still explicitly defines security rules, migrations and business behavior.

### 3. Why a layered monolith?

This personal-finance domain fits one deployable app and database. Controllers, services and repositories separate concerns without network calls between artificial microservices. It is easier to explain, test and run locally.

### 4. What does Spring Data JPA do?

It implements repository interfaces at runtime. Methods such as `findByIdAndUserId` become queries; `JpaSpecificationExecutor` supports dynamic filters; pageable calls request ordered database pages. It delegates actual persistence to the JPA provider.

### 5. What does Hibernate do internally?

Hibernate maps entities to tables and maintains a persistence context. It tracks loaded entities, detects changes and issues SQL at flush. Identity-generated IDs can require an insert immediately. Flush sends SQL but does not commit the surrounding transaction.

### 6. How do REST endpoints work here?

An HTTP method and route select a controller method. Spring binds JSON/query parameters into typed DTOs, validates them, and serializes response records as JSON. Creation returns 201, reads/updates 200, deletion 204, validation 400 and missing resources 404.

### 7. How is money stored safely?

Java uses BigDecimal and PostgreSQL NUMERIC(19,2). Inputs must be positive and have at most two fractional digits. Calculations compare/add/subtract exact decimal values; no float/double is used. Utilization percentages alone are rounded for display with HALF_UP.

### 8. How are relationships represented?

A user owns many categories, transactions and budgets. Transactions/budgets have JPA many-to-one category relationships. Ownership is a scalar userId with actual database foreign keys. Composite category references prevent using another user's category or the wrong type.

### 9. Why not return entities directly?

Entities expose persistence internals and may contain sensitive data or lazy relationships. DTO records define exactly what is returned and prevent clients from supplying ownership, hashes or audit fields.

### 10. How does validation work?

Bean Validation rejects blank fields, invalid emails, zero/negative amounts, excess precision and invalid months. JSON binding rejects unknown enum values and impossible dates. Services enforce cross-field rules such as date order, category ownership, type matching and uniqueness.

### 11. Why validate in both Java and SQL?

Java gives understandable errors before writing. SQL constraints protect integrity during concurrent requests or accidental bypasses. A precheck alone cannot stop two simultaneous inserts; a unique index decides which can commit.

### 12. How does exception handling work?

A controller advice turns domain, validation, parsing and constraint failures into a consistent ApiError. Security failures occur before controllers, so SecurityErrors writes that same structure. Unexpected errors return a generic 500 without SQL details or stack traces.

### 13. How does login work?

The email is normalized and looked up. BCrypt compares the supplied password with the salted stored hash; unknown users still trigger a dummy hash check. Correct credentials receive an HS256 JWT containing user ID, issuer and expiration, with no password information.

### 14. What is the difference between authentication and authorization?

Authentication establishes who the caller is through token validation. Authorization decides which records that caller may use. ExpenseFlow applies the token's user ID in service/repository queries; authentication alone would not prevent ID-based data theft.

### 15. How do you prevent another user changing an ID to access my expense?

The query is `findByIdAndUserId(id, authenticatedUserId)`, not a global ID lookup followed by trusting the caller. If no owned row exists it returns 404. Integration tests repeat read/update/delete with another user's token and check denial and empty lists/exports.

### 16. Is JWT encryption?

No. Claims are readable. The HMAC signature proves integrity/authenticity to a server holding the secret. ExpenseFlow validates HS256, issuer, expiration and a positive numeric subject. HTTPS is still needed to protect tokens and passwords in transit.

### 17. Why BCrypt and a maximum password length?

BCrypt is deliberately expensive and salts each password. Its effective input limit is 72 bytes. Registration accepts 10..72 printable ASCII characters so characters equal bytes; login follows that policy. Passwords are never trimmed, logged or returned.

### 18. Why disable CSRF here?

These stateless APIs accept explicit Authorization headers and do not use automatic browser cookie/session authentication. That changes the CSRF threat model. If cookie authentication is added later, the CSRF configuration must be reconsidered.

### 19. How are budget warnings calculated?

The repository sums persisted monthly expenses by category. A HashMap matches those sums to budget categories. Remaining is limit minus spent. Spent below 80% is BELOW_LIMIT, 80% through 100% is NEAR_LIMIT, and over 100% is EXCEEDED. Recording an expense is still allowed.

### 20. What happens after an expense is edited or deleted?

There is no mutable spent/balance column to update. The next aggregate query sees the new persisted amount, category/date or absence of the row. Integration tests verify the example 5500 spending falls to 4500 after an edit and 2500 after deletion.

### 21. Where is OOP used?

Entities encapsulate fields behind accessors. Services have focused responsibilities and compose repositories/utilities through constructor injection. TimedEntity shares identity/audit behavior through inheritance. DTO records provide immutable value contracts. Interfaces come from Spring Data rather than redundant custom interfaces for every service.

### 22. Where are Java Collections used meaningfully?

BudgetService uses a HashMap keyed by category ID to combine aggregate sums with budgets in linear work over those small result sets. DashboardService uses an EnumMap for income/expense totals and an ordered List for twelve months. A Set whitelists sort fields; Criteria uses a List of optional predicates. Transactions themselves stay filtered/sorted in SQL.

### 23. How does sorting work?

The service accepts only transactionDate or amount and asc/desc. Spring Data turns Sort into SQL ORDER BY. It adds ID ascending as a deterministic tie-breaker. It does not fetch the whole history and call Collections.sort.

### 24. How does pagination work?

A zero-based page and size become LIMIT/OFFSET semantics and a count query. Size is capped at 100; offset is page times size. Large offsets can cost more and changes between separate requests can shift pages. Cursor pagination would be a possible future improvement.

### 25. Explain JOIN, GROUP BY, HAVING and SQL aggregation.

JOIN combines each transaction with its category. GROUP BY produces one group per category. SUM calculates spending within that group. HAVING filters already-aggregated groups, such as totals above a threshold; WHERE filters rows before aggregation. ORDER BY sorts the result. The database guide includes these exact examples.

### 26. How do indexes help?

Indexes organized by user and date/category/type/amount can reduce scans or sorting for matching queries. They also consume space and make writes more expensive. The planner chooses whether to use them. No performance improvement is claimed without representative measurements.

### 27. What is a transaction? Explain atomicity, commit and rollback.

A transaction is one database unit of work. Atomicity means all participating writes commit together or none survive. A successful service return allows commit; unchecked failure triggers rollback. A test creates and flushes two records then deliberately throws; both disappear. Flush is not commit.

### 28. When is read-only appropriate, and why repeatable read?

Read-only fits methods that only fetch/map data and can reduce ORM overhead. It does not replace authorization. REPEATABLE_READ lets multi-query summaries/status and batch exports observe a stable PostgreSQL snapshot so concurrent writes do not mix versions within one response.

### 29. What prevents SQL injection?

Repository queries bind parameters and Criteria builds typed predicates instead of concatenating values into SQL. Sort fields are whitelisted. Literal substring search additionally escapes LIKE wildcards to meet search semantics; wildcard escaping and SQL parameterization solve different problems.

### 30. Why Flyway instead of Hibernate schema update?

Versioned SQL gives a reviewable schema history. Flyway applies each migration once and stores checksums; Hibernate validates mappings at startup. After a migration is deployed, add a new migration for changes rather than silently editing its history.

### 31. How were tests divided?

Money/CSV tests cover pure calculations and escaping. Mockito tests exercise actual service branches and ensure invalid writes never reach persistence. MockMvc slice tests cover HTTP validation/security/error contracts. Spring Boot integration tests use real JWTs, real repositories, migrations and PostgreSQL in Testcontainers. See TESTING/VERIFICATION for actual counts.

### 32. Why use PostgreSQL Testcontainers instead of H2?

The production database behavior matters: composite FKs, expression indexes, native NUMERIC semantics and PostgreSQL SQL support. A disposable real PostgreSQL container catches differences an in-memory substitute might hide. Docker is required and missing Docker fails verification visibly.

### 33. How is CSV export protected?

It scopes every query by user, reuses filters, streams stable 500-row batches, and writes precise decimal amounts. User text is quoted and embedded quotes doubled. A leading apostrophe neutralizes spreadsheet formula markers, including markers after whitespace. Empty results still return a header. Interrupted streams must be retried.

### 34. What bugs or technical challenges actually occurred?

The initial compile found a missing import for HttpRequestMethodNotSupportedException; adding the correct Spring package fixed it. A controller-test JSON literal had a malformed quote replacement, fixed by using a direct escaped JSON string. PowerShell split an unquoted Maven version property; quoting the argument fixed wrapper generation. The host initially had Java 27 and no Maven, so verification used portable Java 21/Maven in a scratch directory. Docker was installed but stopped, then started successfully. Additional observed results, if any, are recorded in VERIFICATION. Do not describe these as production incidents or invented performance work.

### 35. What would you improve next?

Upgrade from the requested publicly unsupported Boot 3.x line before a real deployment. Add rate limiting, email verification/password recovery, refresh-token rotation/revocation if required, optimistic locking, currency rules, cursor pagination and measured query tuning. Large exports could become background jobs. Choose improvements based on a real requirement; do not claim these features are implemented.

## A practical demonstration sequence

1. Start PostgreSQL and the app; open Swagger and register two users.
2. Create Food (EXPENSE) and Salary (INCOME) for user A.
3. Set Food's November 2026 budget to 5000; add expenses 1000, 1500 and 3000.
4. Show EXCEEDED, spent 5500 and remaining -500. Edit/delete an expense and show recalculation.
5. Filter/sort/page transactions, open the dashboard and export CSV.
6. Use user B's token with user A's transaction ID and show 404.
7. Run tests and explain one pure unit test, one HTTP test and the rollback integration test.

When asked what you verified, quote docs/VERIFICATION.md rather than guessing. Be ready to explain why an expense can exceed a budget, why an unowned ID returns 404, why transaction date differs from creation timestamp, and why an exact 80% threshold is NEAR_LIMIT.
