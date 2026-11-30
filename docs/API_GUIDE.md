# API guide

Base URL: `http://localhost:8080`. JSON request bodies use `Content-Type: application/json`. Except registration/login and health/opt-in docs, every endpoint requires `Authorization: Bearer <accessToken>`. User identity always comes from that token. Never pass a user ID. Successful timestamps and IDs below are illustrative, not a claimed execution trace. Examples are independent; create referenced resources before using IDs.

## Contracts and validation

- Types are exactly `INCOME` or `EXPENSE`. Amounts/limits are positive decimal numbers with at most 17 integer digits and 2 fraction digits; zero, negatives and excess precision are rejected.
- Names/descriptions cannot be blank. User names: at most 100 characters; category names: 80; descriptions: 500. Names/descriptions are stripped before saving. Email is valid, at most 254 characters, and normalized to lowercase.
- Registration passwords: 10..72 printable ASCII characters, never trimmed. Login uses the same encoding policy. No password/hash is returned. JWT lifetime defaults to 900 seconds.
- Transaction dates use `YYYY-MM-DD`, and invalid calendar dates are rejected. Future dates are allowed. The list `from`/`to` filters are inclusive; `from <= to`.
- Monthly analytics/budgets require month 1..12 and year 1900..9999. Missing required parameters are 400.
- `minAmount`/`maxAmount` are inclusive, nonnegative with at most two decimals; minimum cannot exceed maximum. `keyword` (max 200 characters) is a case-insensitive literal substring. `%`, `_`, and `!` are escaped, not wildcard operators.
- `page` defaults to 0 and `size` to 20; size 1..100. Offset must fit a signed integer. `sort` is `transactionDate` (default) or `amount`; `direction` is `asc` or `desc` (default). Equal keys sort by ID ascending. Unknown sort fields are rejected.
- Category names are unique per user/type after trimming and case folding; category types are immutable. Budgets only accept expense categories and are unique per user/category/month/year.
- Empty lists are `[]`. Empty pages have `content:[]`, `totalElements:0`, `totalPages:0`. Missing month totals are zero; savings can be negative. A budget with no spending reports zero spent. Categories without expenses are omitted from breakdown.

## Errors

All endpoints can return 401 for missing, expired or invalid tokens (public auth paths excepted), 403 for authenticated access denial, and 500 for an unexpected internal error. Unowned IDs return 404. Database uniqueness/reference races return 409. Validation errors return 400. Unsupported request content types return 415; unavailable response media types return 406. DELETE succeeds with 204 and no body. Error shape:

```json
{
  "timestamp":"2026-11-30T15:30:00Z",
  "status":400,
  "error":"Bad Request",
  "message":"Request validation failed",
  "path":"/api/transactions",
  "fieldErrors":{"amount":"must be greater than 0"}
}
```

Domain/parsing/security errors may have an empty `fieldErrors` object. Do not rely on wording as a machine-readable error code. Internal SQL, stack traces and secrets are never returned.

## Endpoint reference

### POST `/api/auth/register`

Register a user. Public.

Authentication: public. Success: **201**. Errors: 400 invalid name/email/password; 409 duplicate normalized email.

Request:

```json
{
  "name": "Student",
  "email": "student@example.com",
  "password": "Password123!"
}
```

Response example:

```json
{
  "accessToken": "<signed JWT>",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "user": {
    "id": 1,
    "name": "Student",
    "email": "student@example.com"
  }
}
```

### POST `/api/auth/login`

Authenticate. Public.

Authentication: public. Success: **200**. Errors: 400 malformed input; 401 incorrect credentials.

Request:

```json
{
  "email": "student@example.com",
  "password": "Password123!"
}
```

Response example:

```json
{
  "accessToken": "<signed JWT>",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "user": {
    "id": 1,
    "name": "Student",
    "email": "student@example.com"
  }
}
```

### POST `/api/categories`

Create a personal category.

Authentication: Bearer JWT required. Success: **201**. Errors: 400 blank/long name or invalid type; 409 duplicate name for this type.

Request:

```json
{
  "name": "Food",
  "type": "EXPENSE"
}
```

Response example:

```json
{
  "id": 1,
  "name": "Food",
  "type": "EXPENSE"
}
```

### GET `/api/categories?type=EXPENSE`

List categories; optional type is INCOME or EXPENSE.

Authentication: Bearer JWT required. Success: **200**. Errors: 400 invalid type.

Response example:

```json
[
  {
    "id": 1,
    "name": "Food",
    "type": "EXPENSE"
  }
]
```

### PUT `/api/categories/1`

Rename a category. Type cannot change.

Authentication: Bearer JWT required. Success: **200**. Errors: 400 invalid name; 404 missing/not yours; 409 duplicate name.

Request:

```json
{
  "name": "Meals"
}
```

Response example:

```json
{
  "id": 1,
  "name": "Meals",
  "type": "EXPENSE"
}
```

### DELETE `/api/categories/1`

Delete a category without transaction/budget references.

Authentication: Bearer JWT required. Success: **204**. Errors: 404 missing/not yours; 409 category is referenced.

Response body: empty.

### POST `/api/transactions`

Record a transaction.

Authentication: Bearer JWT required. Success: **201**. Errors: 400 invalid amount/date/type or category type mismatch; 404 unknown/foreign category.

Request:

```json
{
  "categoryId": 1,
  "description": "Lunch",
  "amount": 250.5,
  "type": "EXPENSE",
  "transactionDate": "2026-11-15"
}
```

Response example:

```json
{
  "id": 1,
  "categoryId": 1,
  "category": "Food",
  "description": "Lunch",
  "amount": 250.5,
  "type": "EXPENSE",
  "transactionDate": "2026-11-15",
  "createdAt": "2026-11-15T08:00:00Z",
  "updatedAt": "2026-11-15T08:00:00Z"
}
```

### GET `/api/transactions?type=EXPENSE&categoryId=1&from=2026-11-01&to=2026-11-30&minAmount=10&maxAmount=1000&keyword=lunch&sort=amount&direction=desc&page=0&size=20`

Filter, sort and paginate. Every query parameter is optional.

Authentication: Bearer JWT required. Success: **200**. Errors: 400 invalid filter/range/sort/page; 404 unknown/foreign category filter.

Response example:

```json
{
  "content": [
    {
      "id": 1,
      "categoryId": 1,
      "category": "Food",
      "description": "Lunch",
      "amount": 250.5,
      "type": "EXPENSE",
      "transactionDate": "2026-11-15",
      "createdAt": "2026-11-15T08:00:00Z",
      "updatedAt": "2026-11-15T08:00:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

### GET `/api/transactions/1`

Retrieve one transaction.

Authentication: Bearer JWT required. Success: **200**. Errors: 404 missing/not yours.

Response example:

```json
{
  "id": 1,
  "categoryId": 1,
  "category": "Food",
  "description": "Lunch",
  "amount": 250.5,
  "type": "EXPENSE",
  "transactionDate": "2026-11-15",
  "createdAt": "2026-11-15T08:00:00Z",
  "updatedAt": "2026-11-15T08:00:00Z"
}
```

### PUT `/api/transactions/1`

Replace all editable transaction fields.

Authentication: Bearer JWT required. Success: **200**. Errors: 400 validation/type mismatch; 404 missing/not yours or unknown/foreign category.

Request:

```json
{
  "categoryId": 1,
  "description": "Lunch",
  "amount": 250.5,
  "type": "EXPENSE",
  "transactionDate": "2026-11-15"
}
```

Response example:

```json
{
  "id": 1,
  "categoryId": 1,
  "category": "Food",
  "description": "Lunch",
  "amount": 250.5,
  "type": "EXPENSE",
  "transactionDate": "2026-11-15",
  "createdAt": "2026-11-15T08:00:00Z",
  "updatedAt": "2026-11-15T08:00:00Z"
}
```

### DELETE `/api/transactions/1`

Delete a transaction. Future budget/summary reads recalculate.

Authentication: Bearer JWT required. Success: **204**. Errors: 404 missing/not yours.

Response body: empty.

### GET `/api/transactions/export?from=2026-11-01&to=2026-11-30`

Download matching transactions. All list filters apply; export always orders date ascending, then ID, and exports every match.

Authentication: Bearer JWT required. Success: **200**. Errors: 400 invalid filters; 404 unknown/foreign category filter.

Response headers: `Content-Type: text/csv;charset=UTF-8`, `Content-Disposition: attachment; filename=transactions.csv`. Body example:

```csv
transactionDate,type,category,description,amount
2026-11-15,EXPENSE,"Food","Lunch",250.50
```

### POST `/api/budgets`

Set an expense-category monthly budget.

Authentication: Bearer JWT required. Success: **201**. Errors: 400 invalid month/year/limit or income category; 404 unknown/foreign category; 409 duplicate monthly budget.

Request:

```json
{
  "categoryId": 1,
  "month": 11,
  "year": 2026,
  "limitAmount": 5000
}
```

Response example:

```json
{
  "id": 1,
  "categoryId": 1,
  "category": "Food",
  "month": 11,
  "year": 2026,
  "limitAmount": 5000
}
```

### GET `/api/budgets`

List all your budgets, newest year/month first.

Authentication: Bearer JWT required. Success: **200**. Errors: 401 missing/invalid token.

Response example:

```json
[
  {
    "id": 1,
    "categoryId": 1,
    "category": "Food",
    "month": 11,
    "year": 2026,
    "limitAmount": 5000
  }
]
```

### GET `/api/budgets/status?month=11&year=2026`

Report spending against each budget for the required month/year.

Authentication: Bearer JWT required. Success: **200**. Errors: 400 missing/invalid month/year.

Response example:

```json
[
  {
    "id": 1,
    "categoryId": 1,
    "category": "Food",
    "limitAmount": 5000,
    "spent": 5500,
    "remaining": -500,
    "utilizationPercent": 110.0,
    "status": "EXCEEDED"
  }
]
```

### PUT `/api/budgets/1`

Replace category, month, year and limit.

Authentication: Bearer JWT required. Success: **200**. Errors: 400 invalid values/type; 404 missing/not yours or foreign category; 409 duplicate monthly budget.

Request:

```json
{
  "categoryId": 1,
  "month": 11,
  "year": 2026,
  "limitAmount": 5000
}
```

Response example:

```json
{
  "id": 1,
  "categoryId": 1,
  "category": "Food",
  "month": 11,
  "year": 2026,
  "limitAmount": 5000
}
```

### DELETE `/api/budgets/1`

Delete one budget. Does not delete transactions.

Authentication: Bearer JWT required. Success: **204**. Errors: 404 missing/not yours.

Response body: empty.

### GET `/api/dashboard/summary?month=11&year=2026`

Required month/year; sum income and expenses, derive savings and include budget warnings.

Authentication: Bearer JWT required. Success: **200**. Errors: 400 missing/invalid month/year.

Response example:

```json
{
  "month": 11,
  "year": 2026,
  "totalIncome": 20000,
  "totalExpenses": 5500,
  "netSavings": 14500,
  "budgets": [
    {
      "id": 1,
      "categoryId": 1,
      "category": "Food",
      "limitAmount": 5000,
      "spent": 5500,
      "remaining": -500,
      "utilizationPercent": 110.0,
      "status": "EXCEEDED"
    }
  ]
}
```

### GET `/api/dashboard/category-breakdown?month=11&year=2026`

Required month/year; expense-only totals per category, descending total.

Authentication: Bearer JWT required. Success: **200**. Errors: 400 missing/invalid month/year.

Response example:

```json
[
  {
    "categoryId": 1,
    "category": "Food",
    "total": 5500
  }
]
```

### GET `/api/dashboard/top-expenses?month=11&year=2026&limit=5`

Required month/year; optional limit defaults to 5, range 1..100. Descending amount with ID tie-breaker.

Authentication: Bearer JWT required. Success: **200**. Errors: 400 invalid month/year/limit.

Response example:

```json
[
  {
    "id": 1,
    "categoryId": 1,
    "category": "Food",
    "description": "Lunch",
    "amount": 250.5,
    "type": "EXPENSE",
    "transactionDate": "2026-11-15",
    "createdAt": "2026-11-15T08:00:00Z",
    "updatedAt": "2026-11-15T08:00:00Z"
  }
]
```

### GET `/api/dashboard/monthly-trend?year=2026`

Required year; always twelve ordered entries, zeros for missing months.

Authentication: Bearer JWT required. Success: **200**. Errors: 400 missing/invalid year.

Response example:

```json
[
  {
    "month": 1,
    "totalIncome": 0,
    "totalExpenses": 0,
    "netSavings": 0
  },
  {
    "month": 2,
    "totalIncome": 0,
    "totalExpenses": 0,
    "netSavings": 0
  },
  {
    "month": 3,
    "totalIncome": 0,
    "totalExpenses": 0,
    "netSavings": 0
  },
  {
    "month": 4,
    "totalIncome": 0,
    "totalExpenses": 0,
    "netSavings": 0
  },
  {
    "month": 5,
    "totalIncome": 0,
    "totalExpenses": 0,
    "netSavings": 0
  },
  {
    "month": 6,
    "totalIncome": 0,
    "totalExpenses": 0,
    "netSavings": 0
  },
  {
    "month": 7,
    "totalIncome": 0,
    "totalExpenses": 0,
    "netSavings": 0
  },
  {
    "month": 8,
    "totalIncome": 0,
    "totalExpenses": 0,
    "netSavings": 0
  },
  {
    "month": 9,
    "totalIncome": 0,
    "totalExpenses": 0,
    "netSavings": 0
  },
  {
    "month": 10,
    "totalIncome": 0,
    "totalExpenses": 0,
    "netSavings": 0
  },
  {
    "month": 11,
    "totalIncome": 20000,
    "totalExpenses": 5500,
    "netSavings": 14500
  },
  {
    "month": 12,
    "totalIncome": 0,
    "totalExpenses": 0,
    "netSavings": 0
  }
]
```

## Budget interpretation

For limit 5000, spending 3999.99 is BELOW_LIMIT, 4000 through 5000 is NEAR_LIMIT, and 5000.01 or more is EXCEEDED. Three expenses of 1000, 1500 and 3000 produce spent 5500, remaining -500 and utilization 110.00%. Threshold comparisons use exact decimals, before display rounding. POSTing the last expense still returns 201; warnings appear in budget status and dashboard summary. Changing an amount, category or date changes subsequent calculations; deleting an expense removes it from spending.

## CSV usage and safeguards

```bash
curl 'http://localhost:8080/api/transactions/export?type=EXPENSE&from=2026-11-01&to=2026-11-30' \
  -H "Authorization: Bearer $TOKEN" --output transactions.csv
```

CSV quotes every category/description, doubles embedded quotes, preserves commas/newlines, emits CRLF row separators and uses decimal amounts such as `12.50`. A leading formula marker (`=`, `+`, `-`, `@`), including after whitespace/control characters, causes a leading apostrophe to be added to that text cell. Leading tab/newline/carriage return is also neutralized. This intentionally changes the exported representation of suspicious text. Empty exports contain only the header. Export supports the same type/category/date/amount/keyword filters; pagination/sort options are not part of its contract. A stable repeatable-read snapshot prevents offset drift during the download. An interrupted stream must be downloaded again.

## Swagger

Set `SWAGGER_ENABLED=true`, then visit `/swagger-ui/index.html`. The OpenAPI spec at `/v3/api-docs` lists request schemas, query parameters, response schemas, Bearer authentication and status descriptions. This guide supplies concrete examples for every route. Swagger is opt-in and health exposes no database details.
