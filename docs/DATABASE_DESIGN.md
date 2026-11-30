# Database design

The schema is created by `V1__initial_schema.sql`. All IDs are generated `BIGINT` primary keys. Timestamps are `TIMESTAMPTZ` and Java `Instant`; transaction dates are `DATE`/`LocalDate`. Values are `NUMERIC(19,2)`/`BigDecimal` without floating-point arithmetic.

| Table | Purpose and key columns |
|---|---|
| app_users | name, normalized unique email, BCrypt password_hash, creation/update timestamps |
| categories | user_id FK, name, INCOME/EXPENSE type, created_at |
| financial_transactions | user_id FK, category_id, description, positive amount, type, transaction_date, audit timestamps |
| budgets | user_id FK, category_id, month, year, positive limit_amount, audit timestamps |

Relationships are user 1:N categories, user 1:N transactions, user 1:N budgets, category 1:N transactions and category 1:N budgets. No shared categories or cascading deletes are used. Category deletion is restricted by references. Category names are not copied to transaction rows: renaming a category updates the displayed name on historical transactions.

## Constraints and normalization

Email is trimmed/lowercased in Java and constrained in PostgreSQL. Categories have a unique expression index on `(user_id,type,lower(trim(name)))`. Different users and different types may reuse the same name. All required values are NOT NULL; category names cannot be blank. Transactions require positive amounts, a recognized type and a category owned by the same user with the same type. The composite FK `(category_id,user_id,type)` references category `(id,user_id,type)`. Budgets use an expense-only `category_type` column with a default/check and the same composite reference. This column is a database integrity mechanism; it is not client-editable or duplicated financial state.

Budgets are unique on `(user_id,category_id,month,year)`, month is 1..12, year 1900..9999, limit is positive. DTO validation rejects overprecision rather than accepting database rounding. Basic type/ownership/positive checks also exist in services; database constraints remain the last guard against races and bypasses. SQL NUMERIC assignment can round extra fractional digits, so API validation is necessary for the two-decimal contract.

Financial totals are derived, never stored as mutable running balances. This avoids update/delete drift. User data, category definitions, financial events and budget definitions have separate responsibilities.

## Index choices

- `(user_id,transaction_date,id)` supports user/month date scans and stable chronological ordering.
- `(user_id,category_id,transaction_date)` supports category/month spending and category reference checks.
- `(user_id,type,transaction_date)` supports monthly income/expense filtering.
- `(user_id,amount,id)` supports user amount ordering/ranges.
- Unique constraints create indexes for email and monthly budget uniqueness. The category expression index also starts with user_id.

B-tree indexes help matching leading equality columns followed by ranges or sort keys. They incur storage/write cost and do not guarantee the optimizer will select them. `%keyword%` searches on lower(description) generally cannot exploit these B-trees; use EXPLAIN ANALYZE with representative data before considering trigram indexing. No speedup or throughput benchmark is claimed.

## Representative parameterized SQL

The application uses repository/Criteria binding. In these illustrative queries `:userId` must always be the authenticated user's ID, never a trusted request-body value.

```sql
-- JOIN + GROUP BY + ORDER BY: expense totals per category.
SELECT c.id, c.name, SUM(t.amount) AS spent
FROM financial_transactions t
JOIN categories c ON c.id=t.category_id AND c.user_id=t.user_id
WHERE t.user_id=:userId AND t.type='EXPENSE'
  AND t.transaction_date>=:start AND t.transaction_date<:end
GROUP BY c.id,c.name
ORDER BY spent DESC,c.id;

-- HAVING filters groups after aggregation: categories spending over a threshold.
SELECT c.id,c.name,SUM(t.amount) AS spent
FROM financial_transactions t
JOIN categories c ON c.id=t.category_id AND c.user_id=t.user_id
WHERE t.user_id=:userId AND t.type='EXPENSE'
GROUP BY c.id,c.name
HAVING SUM(t.amount)>:threshold
ORDER BY spent DESC;

-- Stable amount sorting and offset pagination.
SELECT t.* FROM financial_transactions t
WHERE t.user_id=:userId
  AND t.transaction_date BETWEEN :fromDate AND :toDate
ORDER BY t.amount DESC,t.id ASC
LIMIT :size OFFSET :offset;
```

`ORDER BY` runs in PostgreSQL, before the page is returned; Java does not load all transactions to sort them. The service whitelists `transactionDate`/`amount` and `asc`/`desc` and adds an ID tie-breaker. Page numbers are zero-based, size is 1..100, offset is `page*size`. A separate count gives total elements/pages. Large offsets may be slow; cursor pagination is future work. Monthly aggregates use `[first day, first day of next month)` to include every date without ambiguous end-of-day timestamps. Trend queries group by month and type within a year; Java fills missing months with zeros.
