# Libra — Packaging, Atlas & Production Deployment Guide

## 1. Single-JAR Production Architecture

In production, one Spring Boot 4.1.3 web service (Java 21 JRE) serves:
- Built React static assets (`/` -> `index.html`, `/assets/**`, `/favicon.svg`) from `BOOT-INF/classes/static/`
- Same-origin REST APIs under `/api/**` (eliminating CORS configuration complexity and cross-domain cookie blockers)
- Stateful HttpSession + CSRF protection backed by MongoDB Atlas (`libra_db`)

---

## 2. Building the Single Runnable JAR Locally

```powershell
# 1. Lint and build React production bundle into frontend/dist
Set-Location frontend
npm.cmd ci
npm.cmd run lint
npm.cmd run build

# 2. Replace backend static folder cleanly and build single JAR (no -DskipTests)
Set-Location ..\backend
$staticDir = 'src\main\resources\static'
if (Test-Path $staticDir) { Remove-Item -Recurse -Force $staticDir }
New-Item -ItemType Directory -Path $staticDir -Force | Out-Null
Copy-Item -Path ..\frontend\dist\* -Destination $staticDir -Recurse -Force

$env:JAVA_HOME = 'C:\Program Files\Java\jdk-26.0.2'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\mvnw.cmd -o "-Daether.syncContext.named.factory=noop" clean package
```

Verify static assets inside `backend/target/libra-0.0.1-SNAPSHOT.jar`:
```powershell
jar tf backend\target\libra-0.0.1-SNAPSHOT.jar | Select-String "BOOT-INF/classes/static/"
```

*(Note: `backend/src/main/resources/static/` is gitignored so generated JS/CSS assets stay cleanly out of Git history.)*

---

## 3. Multi-Stage Docker Build ([`Dockerfile`](../Dockerfile))

1. **Stage 1 (`node:22-alpine`)**: Installs frontend lockfile dependencies via `npm ci` and runs `npm run build`.
2. **Stage 2 (`eclipse-temurin:21-jdk`)**: Resolves Maven dependencies, copies built React files into `src/main/resources/static/`, runs full unit/MockMvc test suite + packages `libra-0.0.1-SNAPSHOT.jar` (`--release 21`).
3. **Stage 3 (`eclipse-temurin:21-jre`)**: Runs `/app/libra.jar` as non-root user `libra`, sets `SPRING_PROFILES_ACTIVE=prod`, `LIBRA_SEED_ENABLED=false`, `LIBRA_DEMO_PASSWORD_RESET=false`, passes `-Djdk.tls.namedGroups=x25519,secp256r1,secp384r1` and `-XX:MaxRAMPercentage=75.0`, and honors host-injected `$PORT`.

Build and test container locally when Docker is installed:
```bash
docker build -t libra:local .
docker run --rm -p 8080:8080 -e MONGODB_URI="mongodb+srv://..." -e SPRING_PROFILES_ACTIVE=default libra:local
```
*(Use `SPRING_PROFILES_ACTIVE=prod` only behind an HTTPS TLS terminator because `application-prod.properties` enables `server.servlet.session.cookie.secure=true`.)*

---

## 4. Environment Variables & Production Profile Guards

| Variable | Local Default | Production Setting | Notes |
|---|---|---|---|
| `MONGODB_URI` | `unconfigured.invalid` fallback | **Required** Atlas SRV URI for `libra_db` | URL-encode password characters; omit `&authMechanism=SCRAM-SHA-256` (`D-009`) |
| `SPRING_PROFILES_ACTIVE` | `default` | `prod` | Enables `server.address=0.0.0.0`, `server.forward-headers-strategy=framework`, `cookie.secure=true`, disables password reset |
| `PORT` | `8080` | Host-assigned (e.g., Render `$PORT`) | Bound by Spring Boot `server.port=${PORT:8080}` |
| `LIBRA_SEED_ENABLED` | `false` | `false` | Keep `false` on normal boots; supply private seed passwords only if seeding an empty DB intentionally |
| `LIBRA_DEMO_PASSWORD_RESET` | `false` | `false` | Blocked in `prod` via both `application-prod.properties` and `@Profile("!prod")` |

---

## 5. MongoDB Atlas Setup & Security Rules

1. Create a scoped database user on `LibraCluster` (`readWrite` limited to target DB `libra_db` or `libra_demo`).
2. Add developer or hosting outbound IP addresses to **Atlas Network Access**. Never leave a temporary `0.0.0.0/0` development rule enabled in production; remove it before deployment and restrict Network Access to hosting-provider outbound IPs.
3. Use standard Atlas SRV URI without forcing `SCRAM-SHA-256` (`D-009`) and retain JDK TLS named group configuration (`-Djdk.tls.namedGroups=x25519,secp256r1,secp384r1`) for JDK 21–26+ stability.

*(Note: Local single-JAR `default` and `prod` smoke tests passed against live Atlas on Windows JDK `26.0.2` running `--release 21` bytecode, confirming `X-Forwarded-Proto: https` preserves `JSESSIONID` `Secure; HttpOnly; SameSite=Lax`; actual Docker build / Java 21 JRE container verification remains to be executed on CI or the selected hosting platform.)*

---

## 6. Deploying to Render (When Approved)

1. Push the verified branch/tag to GitHub once approved (`https://github.com/Optimus-9/Libra.git`).
2. Create a **Render Web Service** connected to the repository with **Runtime: Docker** (`Dockerfile` at repo root).
3. Configure **Health Check Path** as `/api/health`.
4. Add environment variables in Render Dashboard (`MONGODB_URI`, `SPRING_PROFILES_ACTIVE=prod`, `LIBRA_SEED_ENABLED=false`). If initializing a fresh demo database on Render, seed once from a trusted setup run with private passwords, then immediately set `LIBRA_SEED_ENABLED=false`.
5. Allowlist Render's documented static outbound IP ranges in Atlas Network Access.
6. Verify over HTTPS: `/` loads React, `/api/health` returns `200`, `/api/health/db` returns `200`, login sets `HttpOnly; Secure; SameSite=Lax` cookie, CSRF mutations succeed, and `/#/app/dashboard` reloads cleanly.

---

## 7. Rollback Procedure

- If a deployed build or config change fails `/api/health` or `/api/health/db`:
  1. Trigger Render **Rollback to Previous Deploy** (or redeploy prior working Git tag/SHA).
  2. Never run destructive MongoDB drops/reseeds on rollback (`DemoDataInitializer` is additive only; check `loans`/`reservations` counts first).
  3. Rotate `MONGODB_URI` database user password or application passwords immediately if accidental exposure occurred.
