# Order Import & Reporting API  [![CI](https://github.com/Cn1d3/order-import-api/actions/workflows/ci.yml/badge.svg)](https://github.com/Cn1d3/order-import-api/actions/workflows/ci.yml)

A Spring Boot REST API for importing orders from CSV files, browsing stored orders, and retrieving summary reports.

Imports are transactional: either all orders are saved, or the entire import is rolled back.

## Technology stack

- Java 21
- Spring Boot
- Maven Wrapper
- PostgreSQL 17
- Spring Data JPA / Hibernate
- Flyway
- Apache Commons CSV
- OpenAPI / Swagger UI
- JUnit Jupiter and Testcontainers
- Docker Compose

## Features

- CSV upload with field and structure validation
- Duplicate order detection within a file
- Database uniqueness constraint on external order IDs
- Transactional imports with rollback on failure
- Paginated and sortable order listing
- Order lookup by internal ID
- Summary containing the order count and total amount
- Error responses using `application/problem+json`

## Run with Docker Compose

Requirements: Docker with Docker Compose.

Copy the environment template:

```powershell
Copy-Item .env.example .env
```

Set `DB_PASSWORD` in `.env` to a non-empty local development password.

Start the application and database:

```powershell
docker compose up -d --build
```

The application is available at:

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI specification: http://localhost:8080/v3/api-docs

View application logs:

```powershell
docker compose logs -f app
```

Stop the services:

```powershell
docker compose down
```

Database data is retained in a Docker volume. When reusing an existing volume, use the password configured when the database was first initialized.

## CSV format

Files must use UTF-8 encoding and include these headers:

```csv
external_order_id,ordered_at,total_amount
DEMO-001,2026-11-14T18:30:00+01:00,149.90
DEMO-002,2026-11-14T19:00:00+01:00,25.00
```

| Field | Rules |
| --- | --- |
| `external_order_id` | Required, non-blank, at most 255 characters, unique |
| `ordered_at` | Date and time with a UTC offset, such as `2026-11-14T18:30:00+01:00` or `2026-11-14T17:30:00Z` |
| `total_amount` | Non-negative decimal, at most two decimal places, maximum `9999999999999.99` |

Leading and trailing whitespace is trimmed. External order IDs are strings, so leading zeros are preserved.

Required columns may appear in any order. Additional columns are ignored, but each record must contain the same number of values as the header.

Empty files, files without orders, malformed CSV, and invalid field values are rejected.

Amounts are assumed to use a single currency; the API does not perform currency conversion.

## Endpoints

| Method | Path | Description |
| --- | --- | --- |
| POST | `/api/orders/import` | Import a CSV file using the multipart field `file` |
| GET | `/api/orders` | List orders with pagination and sorting |
| GET | `/api/orders/{id}` | Retrieve an order by its internal ID |
| GET | `/api/reports/summary` | Retrieve the order count and total amount |

## Request examples

The following commands use PowerShell and `curl.exe`.

### Import orders

```powershell
curl.exe -i -F "file=@examples/orders-valid.csv" "http://localhost:8080/api/orders/import"
```

Successful response:

```json
{
  "importedCount": 2
}
```

Importing the same orders again returns HTTP `409 Conflict`.

### List orders

```powershell
curl.exe -i "http://localhost:8080/api/orders?page=0&size=10&sort=id,asc"
```

Pagination starts at page `0`.

### Get an order

Use an internal ID returned by the list endpoint:

```powershell
curl.exe -i "http://localhost:8080/api/orders/1"
```

An unknown ID returns HTTP `404 Not Found`.

### Get the summary

```powershell
curl.exe -i "http://localhost:8080/api/reports/summary"
```

For a database containing only the two example orders:

```json
{
  "totalOrders": 2,
  "totalAmount": 174.90
}
```

An empty database returns zero for both values.

## Error examples

Invalid field values return HTTP `400 Bad Request`:

```powershell
curl.exe -i -F "file=@examples/orders-invalid.csv" "http://localhost:8080/api/orders/import"
```

Example response:

```json
{
  "detail": "CSV record 1: total_amount must be a decimal number",
  "instance": "/api/orders/import",
  "status": 400,
  "title": "Bad Request"
}
```

After importing `orders-valid.csv`, import the conflict example:

```powershell
curl.exe -i -F "file=@examples/orders-conflict.csv" "http://localhost:8080/api/orders/import"
```

The request returns HTTP `409 Conflict` because `DEMO-001` already exists. The new order `DEMO-ROLLBACK` is rolled back as part of the same transaction.

## Tests

Requirements: JDK 21 and a running Docker engine.

Run the full build and test suite:

```powershell
.\mvnw.cmd clean verify
```

Tests cover CSV parsing and validation, transactional imports, rollback on conflicts, HTTP endpoints, pagination, and summary reporting.

Integration tests start a separate PostgreSQL container through Testcontainers and do not require the local development database or its password.

## Design

- Controllers handle HTTP requests and responses.
- Services coordinate application logic and transactions.
- The CSV parser validates uploaded records before persistence.
- Spring Data JPA repositories provide database access.
- Response DTOs keep the HTTP contract separate from JPA entities.
- Flyway manages database schema migrations.

The database enforces external order ID uniqueness, including conflicts between concurrent imports.