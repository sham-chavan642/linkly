# AWS deployment readiness

This guide describes a deployment without creating AWS resources. The current application is prepared for ECS Fargate, Amazon RDS for MySQL, Amazon ECR, Cloud Map service discovery, and an HTTPS Application Load Balancer. Keep the API and database in private subnets.

## Architecture and network

- Build and push separate `smarturl-api` and `smarturl-web` images to ECR. Use immutable release tags, such as a commit SHA.
- Run the Nginx frontend as an ECS service on container port `8080`. Terminate HTTPS at the ALB and forward requests to the web task on port `8080`.
- Run the API as a private ECS service on port `8080`, registered in a private Cloud Map namespace. Configure the web task's `API_UPSTREAM` with the API's private discovery name and port.
- Run an encrypted Amazon RDS for MySQL 8.4 instance in private subnets. Permit inbound `3306` only from the API task security group. Enable backups, deletion protection, and Multi-AZ for production.
- Permit ALB ingress only on `443` (and optionally `80` for redirect); permit web-to-API on `8080`; permit API-to-RDS on `3306`. Do not expose the database or API directly to the internet.
- Give ECS task execution roles access only to pull the required ECR images and retrieve the task's named Secrets Manager secrets. Use private-subnet egress appropriate to ECR, secrets, logs, and application dependencies.

Redis is not currently used by the application, so neither Compose nor AWS needs a Redis service. Add ElastiCache only alongside a future application change that actually uses it.

Kafka click-event processing is optional. When enabled in AWS, use a private Amazon MSK cluster and set `KAFKA_ENABLED=true` and `KAFKA_BOOTSTRAP_SERVERS` to its private broker endpoints. Configure TLS with `SPRING_KAFKA_PROPERTIES_SECURITY_PROTOCOL=SSL`. Before production use, create the topic with the required availability settings: the application's topic declaration currently requests three partitions and one replica. If Kafka is not provisioned, keep `KAFKA_ENABLED=false`.

## Build and publish images

Build from the repository root in a Docker environment compatible with the ECS task architecture:

```powershell
docker build -t smarturl-web:<release> .
docker build -t smarturl-api:<release> .\backend
```

Authenticate Docker to ECR, tag each image with its ECR repository URI and immutable release identifier, then push. Do not deploy mutable `latest` tags. The frontend image listens on port `8080` as a non-root user; the API listens on port `8080` as UID `10001`.

## Production configuration

Set `SPRING_PROFILES_ACTIVE=prod` on the API ECS task. The profile rejects implicit local database credentials and configures graceful shutdown, health probes, and structured JSON console logs.

| Variable | Requirement |
| --- | --- |
| `SERVER_PORT` | `8080` |
| `DB_URL` | `jdbc:mysql://<private-rds-endpoint>:3306/<database>?sslMode=VERIFY_IDENTITY&serverTimezone=UTC` |
| `DB_USERNAME`, `DB_PASSWORD` | Inject from Secrets Manager |
| `JWT_SECRET` | Inject from Secrets Manager; at least 32 UTF-8 bytes |
| `PUBLIC_BASE_URL` | Public HTTPS application URL |
| `FRONTEND_ORIGIN` | Exact public HTTPS frontend origin |
| `KAFKA_ENABLED` | `false` unless using MSK |
| `KAFKA_BOOTSTRAP_SERVERS` | Required when Kafka is enabled |

Store database and JWT secrets in AWS Secrets Manager and inject them as ECS secrets, not plaintext task-definition environment values. Set the web task's `API_UPSTREAM` to the private Cloud Map API name and port, for example `smarturl-api.<private-namespace>:8080`.

The development profile remains the default for local runs and Docker Compose. Do not use its local database defaults in a public deployment. The API requires a correctly configured `DB_URL`; use TLS with hostname verification for RDS and do not enable public database access.

## Health checks, migrations, and operations

- Configure the API ECS container health check against `http://127.0.0.1:8080/readyz`. Spring Boot exposes `/livez` and `/readyz` on the application port in the production profile; the readiness group includes database health. `/actuator/health` is also available, with health details hidden.
- Configure the web ECS container health check against `http://127.0.0.1:8080/healthz`. The ALB target group should use the web container port `8080` and its health endpoint.
- Flyway applies versioned schema migrations when the API starts. Back up existing databases and review a migration/baseline plan before connecting any database with existing tables; the initial migration is for a new empty database.
- Send ECS container logs to CloudWatch Logs, set retention, and configure alarms for unhealthy tasks, elevated API errors, and database health. API logs use structured JSON in the production profile. Nginx access logs omit client IP, query strings, referrers, and user-agent values.
- Keep health details private, configure HTTPS and authentication rate limiting at the edge, and use resource limits and autoscaling targets based on observed load.
- Run the CI checks and inspect the release images before updating ECS services. This repository does not automatically deploy images or create AWS resources.

The application provides JWT access tokens and server-side revocation on logout/password change. It does not implement refresh tokens, billing, or Redis caching.
