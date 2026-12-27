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
| `DB_URL` | Backend | `jdbc:mysql://localhost:3306/smarturl?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` |
| `DB_USERNAME` / `DB_PASSWORD` | Backend | `smarturl` / `smarturl-local` when running locally; set them to match your database |
| `JWT_SECRET` | Backend | Required; at least 32 UTF-8 bytes |
| `JWT_EXPIRATION_MS` | Backend | `86400000` (24 hours) |
| `PUBLIC_BASE_URL` | Backend | `http://localhost:8080` locally; Compose defaults to `http://localhost` |
| `FRONTEND_ORIGIN` | Backend | `http://localhost:5173` locally; Compose sets it to `PUBLIC_BASE_URL` |
| `SERVER_PORT` | Backend | `8080` |

Never commit `.env` or `.env.*` files other than `.env.example`, or use the documented local-development database defaults in a public deployment.
The Compose Nginx proxy limits `/api/auth/login` and `/api/auth/register` to 10 requests per minute per client IP, with a burst of 5; excess requests receive HTTP 429. Deployments that bypass this proxy must configure equivalent authentication rate limiting at their edge. Configure HTTPS before exposing the application publicly.

## Run locally

Requirements: Node.js 20+, Java 21+, Maven 3.9+, and MySQL 8.

1. Create an empty `smarturl` database and configure the `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `PUBLIC_BASE_URL`, and `FRONTEND_ORIGIN` environment variables for the API. `JWT_SECRET` must be at least 32 UTF-8 bytes.
2. In `backend`, run `mvn spring-boot:run`.
3. In the project root, run `npm ci` and then `npm run dev`.
4. Open [http://localhost:5173](http://localhost:5173). The Vite proxy forwards API requests to `http://localhost:8080`.

Flyway creates the schema on the first API startup. For a database that already contains tables from an earlier version, back it up and prepare a reviewed baseline/migration before enabling schema validation; the initial V1 migration is intended for a new empty database.

## API outline

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/auth/register` | Register and return an access token |
| POST | `/api/auth/login` | Authenticate and return an access token |
| POST | `/api/auth/logout` | Revoke previously issued access tokens |
| POST | `/api/urls` | Create a short URL |
| GET | `/api/urls?page=0&size=10&search=docs&status=active` | Search, filter, and paginate the signed-in user's links |
| GET | `/api/urls/{id}` | Get owned URL details and daily clicks |
| GET | `/api/urls/{id}/clicks?page=0&size=10` | Get paged click timestamps without visitor identifiers |
| PUT | `/api/urls/{id}/alias` | Change an owned URL's alias |
| PATCH | `/api/urls/{id}/active` | Enable or disable an owned URL |
| DELETE | `/api/urls/{id}` | Delete an owned URL |
| GET | `/api/analytics/summary` | Get aggregate statistics for the signed-in user |
| GET | `/{shortCode}` | Record a click and redirect |
| GET/PUT | `/api/users/me` | Read or update the signed-in user's profile |
| PUT | `/api/users/me/password` | Change password and revoke current sessions |
| GET | `/actuator/health` | Readiness status |

Protected API requests use `Authorization: Bearer <token>`. Destinations must be valid HTTP or HTTPS URLs. The service never fetches a destination URL.

## Checks

- Frontend production build: `npm run build`
- Production dependency audit: `npm audit --omit=dev`
- Backend tests: `cd backend && mvn test`
- Continuous integration: [`.github/workflows/ci.yml`](.github/workflows/ci.yml)
- AWS deployment outline: [`docs/aws-deployment.md`](docs/aws-deployment.md)
- Postman requests: [`postman/SmartURL.postman_collection.json`](postman/SmartURL.postman_collection.json)

Import the Postman collection, set `baseUrl`, `email`, and `password`, then register or log in first. The collection saves the returned JWT for protected requests.

The project does not currently implement refresh tokens, billing, Redis caching, or Kafka analytics queues.
