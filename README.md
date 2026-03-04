# Wiremit Forex Rate Aggregator

A Spring Boot 3.2.0 service that aggregates live currency exchange rates from three public APIs, calculates a weighted average, applies a 10% markup, and exposes JWT-protected REST endpoints.

Supported pairs: **USD-GBP · USD-ZAR · ZAR-GBP**

---

## Quick Start

### Prerequisites
- Java 17+, Maven 3.6+
- MySQL 8.0 running locally **or** Docker

### 1 — Configure environment

```bash
cp .env.example .env
# edit .env and set DB_PASSWORD, JWT_SECRET
# optionally add FIXER_API_KEY and CURRENCY_LAYER_API_KEY
```

### 2a — Run with Maven (local MySQL)

```bash
mvn spring-boot:run
```

### 2b — Run with Docker Compose (MySQL included)

```bash
docker compose up -d
```

The API is available at `http://localhost:8080`.

---

## API Reference

### Authentication

#### Sign Up
```
POST /api/auth/signup
Content-Type: application/json

{
  "username": "alice",
  "email": "alice@example.com",
  "password": "password123"
}
```

#### Login
```
POST /api/auth/login
Content-Type: application/json

{
  "username": "alice",
  "password": "password123"
}
```

Response:
```json
{
  "token": "eyJhbGciOiJIUzUxMiJ9...",
  "type": "Bearer",
  "id": 1,
  "username": "alice",
  "email": "alice@example.com",
  "role": "ROLE_USER"
}
```

Use the `token` value in an `Authorization: Bearer <token>` header for all protected requests.

---

### Rates  *(requires auth)*

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/rates` | Latest rate for all three pairs |
| GET | `/api/rates/{pair}` | Latest rate for one pair, e.g. `USD-GBP` |
| GET | `/api/supported-pairs` | List supported currency pairs |

Example:
```bash
curl http://localhost:8080/api/rates \
  -H "Authorization: Bearer <token>"
```

Response:
```json
[
  {
    "currencyPair": "USD-GBP",
    "baseCurrency": "USD",
    "targetCurrency": "GBP",
    "rate": 0.8690000000,
    "markup": 0.10,
    "timestamp": "2026-03-04T14:00:00"
  }
]
```

---

### Historical Rates  *(requires auth)*

```
GET /api/historical/rates
```

Optional query parameters:

| Param | Example | Description |
|-------|---------|-------------|
| `currencyPair` | `USD-GBP` | Filter by pair |
| `startDate` | `2026-01-01T00:00:00` | Start of range (ISO 8601) |
| `endDate` | `2026-03-31T23:59:59` | End of range (ISO 8601) |

---

### Admin  *(requires ADMIN role)*

```
POST /api/rates/refresh
Authorization: Bearer <admin-token>
```

Triggers an immediate rate refresh from all external APIs without waiting for the hourly schedule.

---

## Testing

### Shell script (mirrors the Postman collection)

```bash
# against local instance
./test-api.sh

# against a custom URL
./test-api.sh http://192.168.1.100:8080
```

The script covers all endpoints in order:
1. Sign up user + admin
2. Login — extracts JWT tokens automatically
3. All rate endpoints (USER token)
4. Rate refresh — USER gets 403, ADMIN gets 200
5. Historical rates with date-range filter
6. Security checks — no token → 401, invalid token → 401

Each check prints `PASS` / `FAIL` and exits with code 1 if any test fails.

### Postman collection

Import `forex-aggregator.postman_collection.json` into Postman or run headlessly with Newman:

```bash
npm install -g newman
newman run forex-aggregator.postman_collection.json \
  --env-var baseUrl=http://localhost:8080
```

The Login request automatically saves the token to the `{{jwtToken}}` collection variable so all subsequent requests authenticate without manual steps.

### Unit tests

```bash
mvn test
```

---

## Rate Aggregation Logic

```
Parallel fetch → ExchangeRate-API (free, no key)
              → Fixer            (requires FIXER_API_KEY)
              → CurrencyLayer    (requires CURRENCY_LAYER_API_KEY)

average   = sum of valid source rates / count
finalRate = average × (1 + 0.10)
```

Fixer and CurrencyLayer free tiers lock to a single base currency (EUR and USD respectively). Cross-rates are derived internally:

```
rate(A → B) = pivotRates[B] / pivotRates[A]
```

If an API key is absent or a call fails, that source is skipped and aggregation continues with the remaining sources. Nothing is saved if all sources fail.

---

## Configuration

All configuration lives in `src/main/resources/application.properties`.
Sensitive values are read from environment variables with defaults for local development.

| Property | Env var | Default |
|----------|---------|---------|
| `spring.datasource.url` | `DB_URL` | `jdbc:mysql://localhost:3306/forex_db` |
| `spring.datasource.username` | `DB_USERNAME` | `forex_user` |
| `spring.datasource.password` | `DB_PASSWORD` | `forex_password` |
| `jwt.secret` | `JWT_SECRET` | dev key (change in prod) |
| `forex.markup` | — | `0.10` |
| `forex.refresh.interval` | — | `3600000` (1 hour) |
| `forex.api.fixer.key` | `FIXER_API_KEY` | *(empty — skipped)* |
| `forex.api.currencylayer.key` | `CURRENCY_LAYER_API_KEY` | *(empty — skipped)* |

---

## Docker

### Build

```bash
docker build -t forex-aggregator .
```

The image is single-stage (`maven:3.8.4-openjdk-17-slim`): Maven builds the jar inside the container, then `dumb-init` runs the application with `CAT` timezone.

### Run

```bash
docker compose up -d
```

Variables are read from `.env` (copy from `.env.example`).

### Push to private registry

```bash
docker push 144.91.121.112:8082/forex-aggregator:latest
```

---

## CI/CD

GitHub Actions workflow at `.github/workflows/ci-cd.yml`:

| Job | When | What |
|-----|------|------|
| `test` | every push & PR | Spins up MySQL 8.0, runs `mvn test` |
| `build-and-push` | push to `main` | `docker build` + push to `144.91.121.112:8082` |
| `deploy` | after push | `docker compose up -d --pull always` on the server |

Required GitHub Secrets: `REGISTRY_USERNAME`, `REGISTRY_PASSWORD`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`, `JWT_SECRET`, `FIXER_API_KEY`, `CURRENCY_LAYER_API_KEY`

---

## Technology Stack

| Layer | Technology |
|-------|-----------|
| Framework | Spring Boot 3.2.0 |
| Security | Spring Security 6 + JJWT |
| Database | MySQL 8.0 (JPA/Hibernate) |
| HTTP client | Spring WebFlux WebClient |
| Resilience | Spring Retry (`@Retryable`) |
| Build | Maven 3 |
| Runtime | Java 17, dumb-init |
| Container | Docker (single-stage, maven:3.8.4-openjdk-17-slim) |
