# Testing

## Commands

Use Java 21 and the checked-in Maven wrapper. Windows: `.\mvnw.cmd test` runs unit and MVC tests. `.\mvnw.cmd verify` also builds the executable jar and runs `*IT` tests through Failsafe against a real PostgreSQL 17 container. Unix: `./mvnw test` / `./mvnw verify`. Docker must be running for verify. An isolated disposable database is configured dynamically; local `.env` is unnecessary. Test-only signing material is explicitly fixed in test annotations, never used by application defaults.

Surefire reports: `target/surefire-reports/`. Failsafe reports: `target/failsafe-reports/`. Integration tests truncate only their disposable container tables before each scenario. They never connect to the user's configured development database. Testcontainers stops its database at test completion.

## Coverage map

| Suite | Behavior checked |
|---|---|
| MoneyTest | Exact 80%/100% thresholds; below/near/exceeded; zero, negative, overprecision and excessive amount rejection; exact decimal arithmetic and utilization |
| CsvTest | Commas, quotes and embedded newlines; empty cells; formula markers including leading whitespace/control characters |
| ServiceRulesTest | Scoped category ownership lookup, category-type mismatch, reference deletion conflict, reject-before-save behavior, inverted filters and sort whitelist |
| TransactionControllerTest | Unauthenticated 401 and error shape, Bean Validation 400 before service invocation, scoped 404, successful 204, unsupported request media type 415 |
| ExpenseFlowIT | Register/login and BCrypt storage; real JWT validation; category CRUD/duplicates; transaction CRUD and cross-user denial; budget CRUD/duplicates; overspending/edit/delete recalculation; SQL summaries/breakdown/top/trends; empty, income-only, expense-only months; filters, ordering, pagination and literal search; CSV headers/scoping/escaping and 501-row batch-boundary export; direct database constraints; failed update preservation; rollback after multiple flushed writes; OpenAPI/Swagger/health |

Mocks isolate service collaborators but assertions exercise service decisions and verify that forbidden writes do not happen. Calculation tests run actual arithmetic. Integration tests exercise the real Spring filter chain, controllers, services, JPA, migration and database rather than mocking those layers. The rollback probe exists only in the test context; it deliberately throws after two flushed writes and asserts that both are absent afterward.

## Results and limits

See [VERIFICATION.md](VERIFICATION.md) for commands, actual counts, resolved failures and final results. A passing test suite proves these scenarios, not universal correctness, throughput, production security or deployment readiness. No H2 fallback or silently skipped Docker suite is configured. No concurrency/load benchmark, external penetration test or browser-driven Swagger interaction was performed unless the verification report explicitly says so. HTTP Swagger availability is checked with MockMvc.
