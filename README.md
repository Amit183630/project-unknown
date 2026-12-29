# Platform Microservices Foundation (Java 25 + Spring Boot 4)

A reusable, product-agnostic foundation of **two microservices** built on modern Java and Spring:

1. **`api-gateway` (`:8080`)** — Spring Cloud Gateway Server WebMVC + Virtual Threads
   - Single entry point & functional routing
   - Stateless **RS256 JWT validation via JWKS** (`/.well-known/jwks.json`)
   - Client header sanitization & trusted identity propagation (`X-User-Id`, `X-User-Roles`, `X-Correlation-Id`)
   - Distributed **Redis-backed rate limiting** (Bucket4j + Lettuce): strict per-IP limit on `/api/v1/auth/**`, per-user limit on `/api/v1/users/**`
   - **Resilience4j** Circuit Breaker & TimeLimiter + retry strictly on safe idempotent methods (`GET`/`HEAD`/`OPTIONS`) + RFC 9457 `ProblemDetail` fallback for all HTTP methods
   - CORS, security headers, Actuator + OpenTelemetry starter

2. **`user-service` (`:8081`)** — PostgreSQL + Flyway + Redis + Mailpit
   - Registration with **6-digit email verification OTP** (CSPRNG + HMAC-SHA256 hashed in Redis + constant-time verification + attempt cap + resend cooldown)
   - Login with **optional per-user 2-step OTP challenge** (`mfaEnabled`)
   - **RS256 JWT access tokens** + public `/.well-known/jwks.json`
   - Opaque **refresh token rotation with family reuse detection** (SHA-256 stored in PostgreSQL)
   - Forgot / reset password, account lockout, soft delete, optimistic locking, **RBAC (`USER`, `ADMIN`)**
   - Virtual-thread `@Async` email delivery with **Spring Framework 7 native `@Retryable` & `@ConcurrencyLimit`**

## Modern Features Used
- **Java 25 LTS**: Virtual Threads, no-pinning `synchronized` (JEP 491), **Scoped Values** (JEP 506), **Compact Object Headers** (JEP 519), Records, Sealed Interfaces + pattern-matching `switch`, UUIDv7 PKs
- **Spring Boot 4.2.1 & Spring Cloud 2026.0.1**: Modular starters, Jackson 3 (`tools.jackson`), JSpecify null-safety, RFC 9457 `ProblemDetail`, native `@Retryable`/`@ConcurrencyLimit`, standalone `spring-boot-starter-opentelemetry`

## Quick Start

### 1. Start local infrastructure
```bash
# Minimal (Postgres, Redis, Mailpit)
docker compose up -d

# With full OpenTelemetry stack (Grafana UI at http://localhost:3000)
docker compose --profile observability up -d
```

- **Mailpit UI** (inspect OTP emails): `http://localhost:8025`
- **Grafana UI** (when observability profile is active): `http://localhost:3000`
- **Swagger UI** (`user-service`): `http://localhost:8081/swagger-ui.html`

### 2. Run the services locally
```bash
# Terminal 1
mvn -pl user-service spring-boot:run "-Dspring-boot.run.profiles=local"

# Terminal 2
mvn -pl api-gateway spring-boot:run "-Dspring-boot.run.profiles=local"
```
*(Or set `OTEL_ENABLED=true` to export traces, logs & metrics to `grafana/otel-lgtm`.)*

To run with **real SMTP mail, Twilio WhatsApp/SMS, and OpenTelemetry (traces + logs + metrics) all enabled**, use the `dev` profile (start `docker compose --profile observability up -d` first):
```powershell
# Set secrets in your shell (never commit them)
$env:MAIL_USERNAME="yourname@gmail.com"
$env:MAIL_PASSWORD="your-16-char-app-password"
$env:TWILIO_ACCOUNT_SID="ACxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"
$env:TWILIO_AUTH_TOKEN="your_auth_token"
$env:TWILIO_SMS_FROM="+1xxxxxxxxxx"

mvn -pl user-service spring-boot:run "-Dspring-boot.run.profiles=dev"
mvn -pl api-gateway spring-boot:run "-Dspring-boot.run.profiles=dev"
```

### 3. Run the React + TypeScript UI (`web-app`)
```powershell
cd web-app
npm install
npm run dev
```
Open `http://localhost:5173`. Vite proxies `/api`, `/actuator`, and `/.well-known` directly to `api-gateway` (`http://localhost:8080`).

### 4. Try the full flow through `api-gateway` (`:8080`)
```bash
# Register (triggers OTP email -> check http://localhost:8025)
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"alice@example.com","displayName":"Alice","password":"Password123!"}'

# Verify email with the 6-digit OTP from Mailpit
curl -X POST http://localhost:8080/api/v1/auth/verify-email \
  -H "Content-Type: application/json" \
  -d '{"email":"alice@example.com","otp":"123456"}'

# Login
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"alice@example.com","password":"Password123!"}'

# Call protected profile endpoint
curl http://localhost:8080/api/v1/users/me \
  -H "Authorization: Bearer <ACCESS_TOKEN>"
```

*(Local profile seeds `admin@platform.local` / `ChangeMe123!` via `BootstrapAdminInitializer`.)*

## Adding a Future Product Microservice
1. Point the new service at `JWKS_URI=http://localhost:8081/.well-known/jwks.json` using `spring-boot-starter-security-oauth2-resource-server`.
2. Add its base URL to `GatewayProperties.Services` and `api-gateway/src/main/resources/application.yml`.
3. Add a Resilience4j `circuitbreaker` instance (e.g. `orderServiceCB`).
4. Add a `RouterFunction` bean in `GatewayRoutesConfig.java` matching `/api/v1/<resource>/**`.

## Running Tests
```bash
mvn clean verify
```
*(Note: Testcontainers tests run automatically when Docker is running and are skipped cleanly otherwise.)*
