# AWS deployment

This deployment outline uses ECS Fargate for the API and web containers, Amazon RDS for MySQL, ECR for images, Cloud Map for private API discovery, and an HTTPS Application Load Balancer. Keep the database in private subnets and do not expose MySQL to the internet.

## 1. Prepare AWS resources

1. Create ECR repositories for `smarturl-api` and `smarturl-web`.
2. Create an encrypted Amazon RDS for MySQL 8.4 instance in private subnets. For production, enable Multi-AZ, automated backups, and deletion protection.
3. Configure security groups so RDS accepts port `3306` only from the API task security group.
4. Create an ECS Fargate cluster, private task subnets with outbound access through a NAT gateway, an internet-facing Application Load Balancer, and an ACM TLS certificate for the application domain.
5. Create a private AWS Cloud Map namespace and register the API ECS service as `smarturl-api`. Allow the web task security group to reach the API task security group on port `8080`.

## 2. Build and publish images

Build from the repository root using a Linux-compatible Docker build environment. Authenticate Docker to ECR, then build:

```powershell
docker build -t smarturl-web:latest .
docker build -t smarturl-api:latest .\backend
```

Tag each image with its ECR repository URI and a release identifier (prefer a commit SHA), then push it. Avoid deploying mutable `latest` tags in production.

## 3. Configure secrets and services

Store database credentials and a cryptographically random `JWT_SECRET` (at least 32 UTF-8 bytes) in AWS Secrets Manager. Inject them into the API ECS task as secrets, not plaintext task-definition values.

Configure the API container with:

- `SERVER_PORT=8080`
- `DB_URL=jdbc:mysql://<private-rds-endpoint>:3306/<database>?useSSL=true&serverTimezone=UTC`
- `DB_USERNAME` and `DB_PASSWORD` from Secrets Manager
- `JWT_SECRET` from Secrets Manager
- `PUBLIC_BASE_URL=https://<application-domain>`
- `FRONTEND_ORIGIN=https://<application-domain>`

Configure the web container with `API_UPSTREAM=smarturl-api.<private-cloud-map-namespace>:8080`; use the actual Cloud Map service discovery name. Route the ALB to the web task on port `80` and keep the API service private. Nginx forwards `/api/` and short-code paths to the API service.

Flyway applies versioned schema migrations when the API starts. For a database that already contains data, take and verify a backup and prepare a reviewed baseline/migration before deploying; the initial V1 migration is for a new empty database.

## 4. Production checks

- Terminate TLS at the ALB with the ACM certificate and redirect HTTP to HTTPS.
- Restrict ALB, ECS, and RDS security-group ingress to their required peers.
- Enable RDS encryption, backups, monitoring, and a tested restore procedure.
- Configure ECS health checks against `/actuator/health`; keep health details private.
- Set CloudWatch log retention and alarms. Nginx access logs omit client IP, query strings, referrers, and user-agent values.
- Set resource limits and autoscaling targets appropriate to observed traffic; keep the API and database in the same AWS region.
- Rotate JWT and database secrets through Secrets Manager and roll ECS tasks after rotation.
- Run the CI workflow and inspect the release image before updating the production ECS services.

The application currently provides JWT access tokens and server-side revocation on logout/password change; it does not implement refresh tokens, billing, or background analytics queues.
