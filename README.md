# SmartURL

SmartURL is a full-stack URL shortener with a React/Vite dashboard and a Java 21 / Spring Boot API backed by MySQL. The product follows a dark-purple glass visual direction and also supports a light theme.

## Technology stack

- Frontend: React 18, React Router, Vite, Axios, Recharts, and Lucide icons.
- Backend: Java 21, Spring Boot 3, Spring Security, Spring Data JPA, and JJWT.
- Persistence: MySQL 8 with Flyway-managed migrations; H2 is used for backend tests.
- Deployment and checks: Docker Compose, Nginx, and GitHub Actions.

## Features

- Responsive landing page, URL shortening, sign-in and registration.
- JWT authentication with BCrypt password hashing and server-side token revocation on logout/password change.
- MySQL-backed short links, custom aliases, expiry, enable/disable, ownership checks, and HTTP 302 redirects.
- Flyway-managed MySQL schema migrations with Hibernate schema validation.
- Privacy-conscious click timestamps and daily aggregate statistics; no visitor IP, device, geographic, or referral data is collected. The Nginx access log also omits those fields.
- Dashboard, server-side link search/filter/pagination, per-link details, click history, analytics, profile/settings, and dark/light themes.
- Docker Compose deployment, GitHub Actions CI, and a Postman collection.

## Architecture

The browser app sends same-origin `/api` requests to the Spring Boot API. In Docker Compose, Nginx serves the built frontend and proxies API requests and short-code redirects to the API; the API stores accounts, links, and click timestamps in MySQL. Flyway manages the schema, while Hibernate validates it at startup. Protected API requests use signed JWTs, and token-version changes revoke existing sessions. Click analytics store timestamps and aggregate counts only, not visitor identifiers.

## Run with Docker Compose

Requirements: Docker Desktop with Docker Compose.

1. Copy `.env.example` to `.env`.
2. Set unique `MYSQL_PASSWORD` and `MYSQL_ROOT_PASSWORD` values, plus a random `JWT_SECRET` of at least 32 characters. Keep `.env` private; it is ignored by Git.
3. Run `docker compose up --build`.
4. Open [http://localhost](http://localhost). The API is available through the same origin at `/api`.

The Compose setup is intended for local development. Before public deployment, configure HTTPS, production secrets and database backups, and use managed production database procedures.

### Environment variables

Docker Compose reads its values from the root `.env` file. For a local API run (`mvn spring-boot:run`), configure the backend variables in your shell or IDE run configuration.

| Variable | Used by | Default / requirement |
| --- | --- | --- |
| `MYSQL_DATABASE` | Docker Compose | `smarturl` |
| `MYSQL_USER` | Docker Compose | `smarturl` |
| `MYSQL_PASSWORD` | Docker Compose | Required; choose a private value |
| `MYSQL_ROOT_PASSWORD` | Docker Compose | Required; choose a private value |
| `SPRING_PROFILES_ACTIVE` | Backend | `dev` in Docker Compose; use `prod` for production |
| `DB_URL` | Backend | `jdbc:mysql://localhost:3306/smarturl?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` |
| `DB_USERNAME` / `DB_PASSWORD` | Backend | `smarturl` / `smarturl-local` when running locally; set them to match your database |
| `JWT_SECRET` | Backend | Required; at least 32 UTF-8 bytes |
| `JWT_EXPIRATION_MS` | Backend | `86400000` (24 hours) |
| `PUBLIC_BASE_URL` | Backend | `http://localhost:8080` locally; Compose defaults to `http://localhost` |
| `FRONTEND_ORIGIN` | Backend | `http://localhost:5173` locally; Compose sets it to `PUBLIC_BASE_URL` |
| `SERVER_PORT` | Backend | `8080` |
| `KAFKA_ENABLED` | Backend | `false` locally; Compose enables Kafka |
| `KAFKA_BOOTSTRAP_SERVERS` | Backend | `localhost:9092` locally; Compose uses `kafka:9092` |
| `RATE_LIMIT_AUTH_MAX_REQUESTS` / `RATE_LIMIT_AUTH_WINDOW` | Backend | `10` / `1m` |
| `RATE_LIMIT_URL_WRITE_MAX_REQUESTS` / `RATE_LIMIT_URL_WRITE_WINDOW` | Backend | `20` / `1m` |
| `RATE_LIMIT_SENSITIVE_WRITE_MAX_REQUESTS` / `RATE_LIMIT_SENSITIVE_WRITE_WINDOW` | Backend | `30` / `1m` |

Never commit `.env` or `.env.*` files other than `.env.example`, or use the documented local-development database defaults in a public deployment.
The API applies configurable fixed-window limits to authentication requests (10 per minute per client IP), URL writes (20 per minute per authenticated user), and other API writes (30 per minute per authenticated user); excess requests receive HTTP 429 with a JSON `message` and `Retry-After` header. The Compose Nginx proxy additionally limits `/api/auth/login` and `/api/auth/register` to 10 requests per minute per client IP, with a burst of 5. The API limiter is per application instance; multi-instance deployments must use a shared rate-limit store or enforce equivalent shared limits at the edge. Redis is not currently configured by this project. Configure HTTPS before exposing the application publicly.

The `dev` profile is the default for local runs and Docker Compose. Production deployments must set `SPRING_PROFILES_ACTIVE=prod`; that profile requires explicit database, JWT, public URL, and frontend origin settings and emits structured JSON logs. See the [AWS deployment guide](docs/aws-deployment.md) for the production environment.

## Run locally

Requirements: Node.js 20+, Java 21+, Maven 3.9+, and MySQL 8.

1. Create an empty `smarturl` database and configure the `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `PUBLIC_BASE_URL`, and `FRONTEND_ORIGIN` environment variables for the API. `JWT_SECRET` must be at least 32 UTF-8 bytes.
2. In `backend`, run `mvn spring-boot:run`.
3. In the project root, run `npm ci` and then `npm run dev`.
4. Open [http://localhost:5173](http://localhost:5173). The Vite proxy forwards API requests to `http://localhost:8080`.

Flyway creates the schema on the first API startup. For a database that already contains tables from an earlier version, back it up and prepare a reviewed baseline/migration before enabling schema validation; the initial V1 migration is intended for a new empty database.

## REST API

The API is served from the same origin as the frontend in Docker Compose (`http://localhost`). For local development, use `http://localhost:8080`. JSON request bodies use `Content-Type: application/json`.

### Authentication and access

Register and login are public. They return a signed JWT in the `token` field; send it as `Authorization: Bearer <token>` on all `/api/urls`, `/api/analytics`, and `/api/users/me` requests. Logout requires a valid token and revokes existing tokens for that account. The public short-code redirect and `/actuator/health` do not require authentication. The API is stateless and does not issue refresh tokens.

| Method | Path | Access | Success |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | Public | `201 Created`, auth response |
| POST | `/api/auth/login` | Public | `200 OK`, auth response |
| POST | `/api/auth/logout` | Bearer token | `204 No Content` |
| POST | `/api/urls` | Bearer token | `201 Created`, URL response |
| GET | `/api/urls` | Bearer token | `200 OK`, paged URL responses |
| GET | `/api/urls/{id}` | Bearer token; owned links only | `200 OK`, URL response with daily clicks |
| GET | `/api/urls/{id}/clicks` | Bearer token; owned links only | `200 OK`, paged click timestamps |
| PUT | `/api/urls/{id}/alias` | Bearer token; owned links only | `200 OK`, updated URL response |
| PATCH | `/api/urls/{id}/active` | Bearer token; owned links only | `200 OK`, updated URL response |
| DELETE | `/api/urls/{id}` | Bearer token; owned links only | `204 No Content` |
| GET | `/api/analytics/summary` | Bearer token | `200 OK`, aggregate analytics |
| GET | `/api/users/me` | Bearer token | `200 OK`, profile |
| PUT | `/api/users/me` | Bearer token | `200 OK`, updated profile |
| PUT | `/api/users/me/password` | Bearer token | `204 No Content` |
| GET | `/{shortCode}` | Public | `302 Found`, `Location` header |
| GET | `/actuator/health` | Public | `200 OK` when healthy |

### Request examples

Register (`name`: 2-80 characters, valid email up to 254 characters, password: 8-72 characters):

```http
POST /api/auth/register
Content-Type: application/json

{"name":"Sam Example","email":"sam@example.com","password":"correct-horse-42"}
```

Create a link (destination: at most 2048 characters and a valid `http` or `https` URL; optional alias: 4-40 letters, numbers, `_` or `-`; optional expiry: ISO-8601 instant in the future):

```http
POST /api/urls
Authorization: Bearer <token>
Content-Type: application/json

{"originalUrl":"https://example.com/guides","customAlias":"my-guides","expiresAt":"2030-01-01T00:00:00Z"}
```

List links with optional `search` (up to 200 characters), `status` (`all`, `active`, `expired`, or `disabled`), and Spring Data `page`/`size` parameters. Page numbering starts at zero; URL-list page size is capped at 50. Click history uses the same paging parameters and caps its page size at 100.

```http
GET /api/urls?page=0&size=10&search=guides&status=active
Authorization: Bearer <token>
```

Change an alias with `PUT /api/urls/{id}/alias` and `{"customAlias":"new-guides"}`. Toggle availability with `PATCH /api/urls/{id}/active` and `{"active":false}`. Change a profile with `PUT /api/users/me` and `{"name":"Sam Example"}`; change a password with `PUT /api/users/me/password` and `{"currentPassword":"old-password","newPassword":"new-password-42"}`.

### Response examples

Registration and login return the same shape:

```json
{
  "token": "<signed-jwt>",
  "user": {
    "id": 12,
    "name": "Sam Example",
    "email": "sam@example.com",
    "createdAt": "2026-01-01T12:00:00Z"
  }
}
```

URL creation and URL updates return:

```json
{
  "id": 34,
  "originalUrl": "https://example.com/guides",
  "shortCode": "my-guides",
  "shortUrl": "http://localhost/my-guides",
  "clickCount": 0,
  "active": true,
  "createdAt": "2026-01-01T12:00:00Z",
  "expiresAt": "2030-01-01T00:00:00Z",
  "dailyClicks": []
}
```

For `GET /{shortCode}`, the API does not return a JSON body: it responds with `302 Found` and a `Location` header containing the destination. Each successful redirect records a click. Disabled or expired links return `410 Gone`; unknown codes return `404 Not Found`.

### Validation and errors

API errors use a JSON object with a `message` field, for example:

```json
{"message":"Enter a valid http or https URL."}
```

Common statuses are `400 Bad Request` for invalid fields, parameters, or URL input; `401 Unauthorized` when credentials are incorrect or a bearer token is missing, invalid, expired, or revoked; `404 Not Found` for unknown resources or links not owned by the caller; `409 Conflict` for duplicate email/alias values; `410 Gone` for disabled or expired short links; and `429 Too Many Requests` when a configured API rate limit is exceeded.

Destinations must be valid HTTP or HTTPS URLs and may not include embedded user information. Reserved aliases such as `login` and `register` are rejected. SmartURL revalidates the stored destination before redirecting, refuses malformed or unsafe legacy targets with `410 Gone`, and never fetches destinations.

## Checks

- Frontend production build: `npm run build`
- Production dependency audit: `npm audit --omit=dev`
- Backend tests: `cd backend && mvn test`
- Continuous integration: [`.github/workflows/ci.yml`](.github/workflows/ci.yml)
- AWS deployment outline: [`docs/aws-deployment.md`](docs/aws-deployment.md)
- Postman requests: [`postman/SmartURL.postman_collection.json`](postman/SmartURL.postman_collection.json)

Import the Postman collection, set `baseUrl`, `email`, and `password`, then register or log in first. The collection saves the returned JWT for protected requests.

The project does not currently implement refresh tokens, billing, or Redis caching. Kafka click-event processing is optional and can be disabled when no broker is configured.
