# SmartURL

SmartURL is a full-stack URL shortener with a React/Vite dashboard and a Java 21 / Spring Boot API. The product uses the dark-purple glass visual direction of the supplied UI reference, and also supports a light theme.

## What is implemented

- Responsive landing page, URL creation, sign-in and registration.
- JWT authentication, BCrypt password hashing, protected API routes, and account profile/password updates.
- MySQL-backed short links, custom aliases, expiry, enable/disable, ownership checks, and HTTP 302 redirects.
- Privacy-conscious click event counts and daily aggregate click analytics (no raw IP, device, geographic, or referral data is collected).
- Dashboard, paginated link list, per-link details, analytics, profile/settings, and theme selection.
- Docker Compose deployment for the frontend, API, and MySQL.

## Run with Docker Compose

Requirements: Docker Desktop with Docker Compose.

1. Copy `.env.example` to `.env`.
2. Set unique `MYSQL_PASSWORD` and `MYSQL_ROOT_PASSWORD` values, plus a random `JWT_SECRET` of at least 32 characters. Keep `.env` private; it is ignored by Git.
3. Run `docker compose up --build`.
4. Open [http://localhost](http://localhost). The API is available through the same origin at `/api`.

The Compose setup is intended for local development. Before public deployment, configure HTTPS, production secrets and database backups, and use managed/production database migration practices rather than relying on Hibernate schema updates.

## Run locally

Requirements: Node.js 20+, Java 21+, Maven 3.9+, and MySQL 8.

1. Create a `smarturl` database and configure the `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `PUBLIC_BASE_URL`, and `FRONTEND_ORIGIN` environment variables for the API. `JWT_SECRET` must be at least 32 UTF-8 bytes.
2. In `backend`, run `mvn spring-boot:run`.
3. In the project root, run `npm ci` and then `npm run dev`.
4. Open [http://localhost:5173](http://localhost:5173).

## API outline

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/auth/register` | Register and return a JWT |
| POST | `/api/auth/login` | Authenticate and return a JWT |
| POST | `/api/urls` | Create a short URL |
| GET | `/api/urls?page=0&size=10` | List the signed-in user's URLs |
| GET | `/api/urls/{id}` | Get owned URL details and daily clicks |
| PUT | `/api/urls/{id}/alias` | Change an owned URL's alias |
| PATCH | `/api/urls/{id}/active` | Enable or disable an owned URL |
| DELETE | `/api/urls/{id}` | Delete an owned URL |
| GET | `/api/analytics/summary` | Get aggregate statistics for the signed-in user |
| GET | `/{shortCode}` | Record a click and redirect |
| GET/PUT | `/api/users/me` | Read or update the signed-in user's profile |
| PUT | `/api/users/me/password` | Change the signed-in user's password |

Protected API requests use `Authorization: Bearer <token>`. Accepted destinations must use `http` or `https`; private IPs and hostnames are not fetched by the application.

## Checks

- Frontend production build: `npm run build`
- Backend tests: `cd backend && mvn test`
