# Architecture

## Layers and request flow

```mermaid
flowchart LR
    Client --> Security[Spring Security JWT validation]
    Security --> Controller[Controller and validated DTO]
    Controller --> Service[Service and ownership rules]
    Service --> Repository[Spring Data repository]
    Repository --> DB[(PostgreSQL)]
```

For `POST /api/transactions`, the resource-server filter validates a Bearer token's HS256 signature, expiration, issuer and positive numeric subject. `CurrentUser` reads that subject from Spring Security's authenticated context. The controller validates the input record and delegates with this user ID. `TransactionService` checks a positive, two-decimal amount and loads the category using **both** category ID and user ID. It rejects a category/transaction type mismatch before modifying state. JPA inserts the entity; PostgreSQL checks foreign keys, ownership/type consistency and positive amounts. A DTO is mapped inside the transaction and returned with HTTP 201.

Request bodies cannot choose `userId`, IDs, timestamps or password hashes. Scoped lookups deliberately return 404 for another user's resource, hiding whether that ID exists. Lists, aggregate queries, search and exports all include the authenticated user ID. Authentication itself uses a normalized email lookup; it must find a user before a user ID is known.

## Dependency injection and annotations

Spring constructs components and supplies dependencies through constructors. `@SpringBootApplication` enables auto-configuration/component scanning. `@RestController` produces JSON HTTP responses; `@RequestMapping`, `@GetMapping` and related annotations map routes. `@Valid` applies Bean Validation to input DTOs. `@Service` holds business rules; Spring Data supplies repository implementations. `@Entity`, `@Id`, `@ManyToOne` and `@Column` describe relational mappings. `@RestControllerAdvice` centralizes errors. `@ConfigurationProperties` binds and validates JWT settings. Records define immutable request/response contracts; entities stay mutable for Hibernate.

Concrete services avoid unnecessary interfaces. Inheritance shares IDs/audit timestamps through `TimedEntity`; categories have creation timestamps only. Utility classes centralize exact money math, month validation, mapping, and CSV escaping. No controller performs financial calculations or database access.

## Persistence

JPA is the persistence API; Hibernate implements it by generating SQL, tracking managed entities and flushing changes. Spring Data repositories reduce CRUD boilerplate, while explicit JPQL aggregate queries run `SUM`/`GROUP BY` in PostgreSQL. `Specification` builds parameterized Criteria predicates. To-one category fetches avoid lazy-loading after a transaction closes and unnecessary per-row category queries. `open-in-view=false` prevents hidden database work during JSON serialization.

A user owns many categories, transactions and budgets. Financial transactions and budgets map a lazy `@ManyToOne` category relationship. Ownership uses a scalar `userId` field deliberately: the service needs the authenticated ID, not a loaded User object. PostgreSQL maintains actual user foreign keys. Composite category foreign keys additionally enforce ownership and type consistency even if an application bug bypasses checks. Flyway is the only schema author; Hibernate uses `ddl-auto=validate`.

## Authentication and authorization

Registration normalizes email, checks uniqueness, BCrypt-hashes the password with cost 12 and saves the user. Login checks BCrypt; unknown emails still run a dummy hash comparison. Both return a short-lived JWT with issuer, subject, issued-at and expiration, alongside a safe user DTO. Tokens contain no password/hash. The Base64 signing key is required from the environment and validated for minimum 256-bit length. Only HS256 is accepted. Expiration uses zero clock skew; synchronize clocks on real hosts. No refresh or revocation store is included; a stolen token remains valid until expiry.

The filter chain is stateless, disables request caching, and accepts explicit Bearer headers rather than a session cookie. CSRF is disabled because these APIs do not use automatic browser cookie authentication. No permissive CORS policy is configured. Registration/login, opt-in Swagger resources and a minimal health endpoint are public. All other requests require authentication. Authentication establishes identity; services enforce data authorization.

## Transaction boundaries and consistency

Writes have service-level `@Transactional`: validation, ownership checks, mutation and database flush happen in one unit. A normal return commits. An unchecked exception rolls back all joined writes, including SQL already flushed; **flush is not commit**. The integration rollback probe creates a category, creates a transaction, flushes both, then throws; neither persists.

Read-only service transactions keep mapping and database reads together and give Hibernate a read optimization hint; they are not an authorization mechanism. Summary/status/export use PostgreSQL REPEATABLE_READ so their multiple queries observe a consistent snapshot. Single-query aggregate methods use ordinary read-only transactions. Method calls across service beans use Spring proxies; internal calls do not create a separate boundary. Budget status joins category aggregate results to budgets with a `HashMap`; no duplicate mutable balance is stored. Changes to transaction category/date/amount therefore affect the next calculation automatically.

Service prechecks provide readable duplicate/reference errors, while constraints close race windows. Concurrent duplicate inserts cannot both commit. Concurrent writes to an existing row currently use last committed write semantics. A category-delete race can yield the generic constraint conflict instead of a specific precheck message; correctness remains protected.

## Error and export handling

`GlobalExceptionHandler` converts domain, validation, parsing, constraint and unexpected failures into `ApiError`. Security filters use `SecurityErrors` to produce the same JSON shape for 401/403 before controllers run. No internal database message or stack trace is returned. Field validation errors identify fields without echoing passwords. Cross-owner reads/updates/deletes return 404; 403 is reserved for an authenticated access denial.

CSV headers and invalid-filter checks are resolved before streaming begins. Export captures the authenticated ID and calls a transactional service from the async callback, reads 500-row batches in stable date/ID order, quotes user text, neutralizes leading formula characters, and clears the persistence context after each batch. MVC uses a bounded export executor (2 core/4 maximum workers, queue capacity 32) and a 120-second asynchronous request timeout. An I/O or database failure after HTTP headers are sent can terminate the download; JSON error replacement is then impossible. This is an explicit streaming limitation.
