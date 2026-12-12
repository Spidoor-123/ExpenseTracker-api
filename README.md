# Expense Tracker API

[![CI](https://github.com/Spidoor-123/ExpenseTracker-api/actions/workflows/ci.yml/badge.svg)](https://github.com/Spidoor-123/ExpenseTracker-api/actions/workflows/ci.yml)

A secure REST API for tracking personal expenses, built with **Java 21, Spring Boot 4, Spring Security (JWT), Spring Data JPA and PostgreSQL**.
It is tested with JUnit 5, Mockito and MockMvc, runs in Docker, and deploys to AWS through GitHub Actions.

## Features

- **JWT authentication**: register and log in to get a signed token. Passwords are hashed with BCrypt and the API keeps no sessions.
- **Per-user data isolation**: every query is scoped to the logged-in user. Another user's expense returns `404`, so ids are not leaked.
- **CRUD** for expenses, with Bean Validation and consistent JSON error responses.
- **Pagination, sorting and filtering**: by category, date range, amount range and text search, built with JPA Specifications. Page size is capped at 100 and only allow-listed sort fields are accepted.
- **Spending summary**: total and per-category totals for a date range, from a SQL `GROUP BY` aggregate query.
- **Flyway** database migrations with indexes for the common query paths.
- **OpenAPI / Swagger UI** documentation.
- **33 automated tests**: unit and integration, about 96% line coverage measured with JaCoCo.
- **Docker** multi-stage image (non-root, health check) and a Docker Compose setup with PostgreSQL.
- **CI/CD**: GitHub Actions builds and tests every push. A deploy workflow ships the image to **AWS (ECR + EC2 + RDS PostgreSQL)**.

## Architecture

```mermaid
flowchart LR
    Client -->|HTTPS + Bearer JWT| Filter[JwtAuthFilter]
    Filter --> Controllers
    subgraph Spring Boot app
        Controllers[Auth / Expense controllers] --> Services
        Services --> Repos[JPA repositories + Specifications]
    end
    Repos --> DB[(PostgreSQL)]
```

| Layer | Package |
|---|---|
| Auth endpoints | `auth` |
| JWT, filter, security rules | `security` |
| Expense CRUD, filters, summary | `expense` |
| Users | `user` |
| Error handling, paging DTO, OpenAPI | `common` |

## Run locally

**With Docker (recommended).** This needs only Docker.

```bash
docker compose up --build
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

Stop it with `docker compose down`. Add `-v` to also delete the database.

**Without Docker.** This needs Java 21+ and a PostgreSQL database called `expensetracker`.

```bash
DB_URL=jdbc:postgresql://localhost:5432/expensetracker DB_USERNAME=postgres DB_PASSWORD=postgres ./mvnw spring-boot:run
```

### Configuration

| Variable | Default | Notes |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/expensetracker` | |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / `postgres` | |
| `JWT_SECRET` | dev-only value | **Set in production**, at least 32 characters |
| `JWT_EXPIRATION_MS` | `3600000` (1 hour) | |

## API

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| POST | `/api/auth/register` | – | Create an account and get a JWT |
| POST | `/api/auth/login` | – | Log in and get a JWT |
| POST | `/api/expenses` | JWT | Create an expense |
| GET | `/api/expenses` | JWT | List with pagination, sorting and filters |
| GET | `/api/expenses/{id}` | JWT | Get one expense |
| PUT | `/api/expenses/{id}` | JWT | Update an expense |
| DELETE | `/api/expenses/{id}` | JWT | Delete an expense |
| GET | `/api/expenses/summary` | JWT | Totals per category for a date range |

**List query parameters:** `page`, `size` (max 100), `sort` (`date`, `amount`, `title`, `category`, `createdAt`, plus `,asc` or `,desc`), `category`, `startDate`, `endDate`, `minAmount`, `maxAmount`, `q`.

Categories: `FOOD, TRANSPORT, HOUSING, UTILITIES, HEALTH, ENTERTAINMENT, SHOPPING, EDUCATION, TRAVEL, OTHER`

### Example

```bash
# 1. Register (returns accessToken)
curl -X POST localhost:8080/api/auth/register -H "Content-Type: application/json" \
  -d '{"name":"Alice","email":"alice@example.com","password":"Password123"}'

TOKEN=<accessToken from the response>

# 2. Add an expense
curl -X POST localhost:8080/api/expenses -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"title":"Groceries","amount":54.20,"category":"FOOD","date":"2026-12-01"}'

# 3. FOOD expenses in December, biggest first, 5 per page
curl "localhost:8080/api/expenses?category=FOOD&startDate=2026-12-01&endDate=2026-12-31&sort=amount,desc&size=5" \
  -H "Authorization: Bearer $TOKEN"

# 4. Monthly summary
curl "localhost:8080/api/expenses/summary?startDate=2026-12-01&endDate=2026-12-31" -H "Authorization: Bearer $TOKEN"
```

Paged response:

```json
{
  "content": [{ "id": 1, "title": "Groceries", "amount": 54.20, "category": "FOOD", "date": "2026-12-01", "...": "..." }],
  "page": 0, "size": 5, "totalElements": 1, "totalPages": 1, "first": true, "last": true
}
```

Error response, the same shape everywhere:

```json
{ "timestamp": "...", "status": 400, "error": "Bad Request", "message": "Validation failed",
  "path": "/api/expenses", "fieldErrors": { "amount": "must be greater than or equal to 0.01" } }
```

## Tests

```bash
./mvnw verify          # runs all tests; coverage report in target/site/jacoco/index.html
```

| Test class | Type | What it covers |
|---|---|---|
| `JwtServiceTest` | Unit | Valid, expired, tampered and foreign-key tokens |
| `ExpenseServiceTest` | Unit (Mockito) | Business rules, ownership checks, summary maths |
| `AuthControllerIntegrationTest` | Integration (MockMvc + H2) | Register, login, duplicate email, bad password, validation |
| `ExpenseControllerIntegrationTest` | Integration (MockMvc + H2) | Full CRUD, 401 without token, user isolation, pagination, every filter, summary |

## Deployment (AWS)

`.github/workflows/deploy-aws.yml` builds the Docker image, pushes it to **Amazon ECR** and runs it on an **EC2** instance. The instance connects to an **Amazon RDS PostgreSQL** database. You start it by hand from the Actions tab.
The AWS setup steps are in [docs/AWS_DEPLOYMENT.md](docs/AWS_DEPLOYMENT.md). That file is coming soon.

## Tech stack

Java 21 · Spring Boot 4 · Spring Security · JJWT · Spring Data JPA / Hibernate · PostgreSQL · Flyway · springdoc-openapi · JUnit 5 · Mockito · MockMvc · H2 · JaCoCo · Docker · GitHub Actions · AWS (ECR, EC2, RDS)
