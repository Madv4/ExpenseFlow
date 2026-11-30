# Final verification report

Verified on **30 November 2026, Asia/Kolkata**. Final clean verification completed at **21:16:10 IST**.

## Outcome

ExpenseFlow implements all requested backend feature groups: JWT registration/login, owned category/transaction/budget management, monthly budget warnings, dashboard aggregation, filtered search/sorting/pagination, formula-safe CSV export, migrations, Swagger and local PostgreSQL configuration. There are **21 API operations**. Required implementation work is complete; no required test suite was skipped or left unexecuted.

**Final build: SUCCESS. Tests: 54 run, 0 failures, 0 errors, 0 skipped.**

| Suite | Tests | Failures | Errors | Skipped |
|---|---:|---:|---:|---:|
| CsvTest | 9 | 0 | 0 | 0 |
| MoneyTest | 12 | 0 | 0 | 0 |
| ServiceRulesTest | 6 | 0 | 0 | 0 |
| TransactionControllerTest | 5 | 0 | 0 | 0 |
| ExpenseFlowIT | 22 | 0 | 0 | 0 |

The unit/MVC total is **32**; the PostgreSQL integration total is **22**. Parameterized cases count as individual executions. Text summaries are preserved in [verification/](verification/). The normal full reports remain in `target/surefire-reports` and `target/failsafe-reports` in the working repository; those generated target files are excluded from the source ZIP.

## Environment

- Windows 11 x64; Eclipse Temurin Java **21.0.13.1** (portable tool in workspace scratch directory).
- Maven **3.9.11**, including a verified checked-in wrapper.
- Spring Boot **3.5.16**, Hibernate **6.6.53.Final**, springdoc **2.8.17**.
- Docker Desktop engine **29.8.1**; actual container PostgreSQL **17.12** from `postgres:17-alpine`; Testcontainers **1.21.4**.

The host initially exposed Java 27 and no Maven executable. Portable Java 21 and Maven were downloaded under `work/tools` to run the requested stack without changing the system Java installation. Docker was installed but its engine was stopped; starting Docker Desktop made the real PostgreSQL tests available.

## Commands executed and results

Commands below use repository-root notation where possible; the tool session used `-f outputs/expenseflow/pom.xml` from the parent workspace. `mvn` in early attempts refers to the downloaded portable Maven executable. JAVA_HOME pointed to the portable JDK 21 for every build.

| Command/action | Actual result |
|---|---|
| `java -version`, tool inventory, workspace inspection | Empty application workspace; system Java 27; Maven absent; Docker installed |
| Portable JDK 21/Maven download and `mvn -version` | Java 21.0.13.1 / Maven 3.9.11 available |
| `docker version` then start Docker Desktop | Initially engine unavailable; subsequent Docker connection succeeded |
| `mvn test` (first compilation) | Failed: missing Spring exception import; fixed |
| `mvn wrapper:wrapper -Dmaven=3.9.11` in PowerShell | Unquoted property was split by PowerShell; wrapper generation rerun with quoted argument |
| `mvn wrapper:wrapper '-Dmaven=3.9.11'` | SUCCESS; generated wrapper scripts/properties |
| Early `mvn verify` attempts | Test compilation caught a malformed JSON literal and a helper named status shadowing MockMvc's status matcher; fixed both |
| `mvn verify` after fixes | SUCCESS: initial 31 unit/MVC + 19 integration cases |
| `mvnw.cmd -version` | Wrapper downloaded/used Maven 3.9.11 with JDK 21 |
| `mvnw.cmd -B -ntp clean verify` (final code) | SUCCESS: 32 unit/MVC + 22 PostgreSQL integration executions; executable jar produced |
| Google Java Format 1.28.0, `--replace` over Java sources | Sources formatted before final clean build |
| `scripts/dev.ps1 -SetupOnly` | Created random local credentials and loaded allowed environment variables |
| `docker compose -p expenseflow-verify config --quiet` with project compose/env files | Configuration valid |
| `docker compose -p expenseflow-verify up -d --wait` with those files | Named volume created; PostgreSQL health check passed |
| `java -jar target/expenseflow-1.0.0.jar` with local DB/JWT environment | Embedded Tomcat started on port 8080; Flyway applied V1 and Hibernate schema validation succeeded |
| Python HTTP smoke harness (`work/smoke.py`) | Passed after correcting the harness to recognize Actuator's vendor `+json` media type |
| `git init -b main`, `git check-ignore .env target/expenseflow-1.0.0.jar` | Local Git repository initialized; environment/build outputs correctly ignored; no remote or commit created |

The verification Compose project was separate from development, named `expenseflow-verify`. After testing, its application process, container, network and newly created volume were removed, and its generated `.env` was removed. No user database was used. Docker Desktop itself remains available. Source packages contain `.env.example`, never a signing secret or generated database password.

## Live HTTP observations

This was a real server from the packaged jar, independent of MockMvc:

- Health returned UP. Registration returned 201; login returned 200 and usable signed tokens.
- Created an owned Food expense category and a 5000 budget. Three POSTed expenses (1000, 1500, 3000) were accepted.
- Status returned spent **5500**, remaining **-500**, status **EXCEEDED**.
- Editing the last expense to 2000 produced NEAR_LIMIT; deleting it reduced spent to 2500.
- Another user's request for the first user's transaction returned **404**; an unauthenticated list request returned **401**.
- Dashboard returned expenses 2500 and savings -2500 for the expense-only month.
- CSV returned an attachment with two remaining transactions and a header.
- Swagger UI HTML returned 200; OpenAPI contained all **21 operations**, common ApiError schemas and public auth security overrides. The retrieved spec is saved as [openapi.json](openapi.json).

See [live-smoke.txt](verification/live-smoke.txt) for recorded outcomes. Swagger HTML availability was verified over HTTP; no interactive browser workflow was performed.

## Verified database and transaction behavior

Fresh PostgreSQL integration containers applied V1 successfully and Hibernate validated entity mappings. Tests directly attempted invalid positive-amount, category ownership/type, case-insensitive category uniqueness, budget month/type, monthly budget uniqueness and email uniqueness writes. PostgreSQL rejected them. A multi-step test flushed a new category and a transaction, deliberately threw an unchecked exception and verified both writes were rolled back. Failed transaction updates retained the previous amount. Budget spending updated correctly after expense edits/deletions. A 501-row CSV test crossed the 500-row batch boundary with no missing/repeated rows.

## Limits and remaining risks

No known failing required feature or test remains. This does **not** establish production readiness. No load/concurrency benchmark, external penetration test, cloud deployment, production hardening, rate limiting, recovery flows, token revocation or frontend was implemented or verified. The requested Boot 3.x line has ended public support; plan a supported-version upgrade before public deployment. Concurrent row updates currently use last committed write semantics. Long CSV downloads hold a database snapshot and are subject to a 120-second MVC timeout and bounded executor; failures after headers can interrupt a stream. Monetary data uses one implicit currency, without conversion. Mockito emits a Java-agent self-attachment warning on Java 21; it did not fail or skip tests.

## Reproduce

1. Use JDK 21 and start Docker Desktop.
2. Run `mvnw.cmd clean verify` (Unix: `./mvnw clean verify`) from the repository; Docker is required for the integration phase.
3. Run `scripts/dev.ps1` in PowerShell 7 for the local server/database, or export variables as described in README. Open Swagger and follow the interview-guide demonstration.
4. For a fast offline-after-dependencies unit/MVC check use `mvnw.cmd test`; do not interpret that as an integration run.

Study the interview guide first, then follow TransactionController → TransactionService → CategoryService → TransactionRepository and V1 SQL. Read MoneyTest and the integration rollback test alongside the implementation.
