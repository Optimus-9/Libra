# Libra — Smart Library Management System

Libra is a full-stack editorial library management web application built with **Java 21**, **Spring Boot 4.1.3**, **MongoDB Atlas (Spring Data MongoDB)**, and **React 19 + Vite + Tailwind CSS v4**. All domain rules, authentication, circulation workflows, fines, FIFO reservations, explainable recommendations, typo-tolerant catalogue search, and analytics execute authoritatively in Java; React handles presentation, form validation UX, HashRouter navigation, and same-origin `/api` calls.

---

## Implemented Features (the system)

### Core Library Operations ()
- **Role-Based Session Security**: Stateful Spring Security session cookies (`HttpOnly`, `SameSite=Lax`, `Secure` in `prod`), `BCryptPasswordEncoder` (10–72 UTF-8 byte policy), session-backed CSRF (`GET /api/auth/csrf` with `Cache-Control: no-store`), JSON `401`/`403`/`404`/`429` error responses, and bounded expiring login rate limiting (`LoginRateLimiter` + `LoginRateLimitFilter`).
- **Book Catalogue & Physical Locator**: Searchable/filterable catalogue with `ShelfLocation` composition (`floor`, `rack`, `shelf`), ISBN normalization, controlled stock adjustments (`PATCH /api/books/{id}/stock`), and soft archival (`DELETE /api/books/{id}`).
- **Member Directory**: Librarian management of student accounts (unique institutional email and uppercase `studentCode`, inactive-account borrow blocking).
- **Thread-Safe Circulation & Fines**: Single JVM `ReentrantLock` in `CirculationCoordinator` spanning Spring Data MongoDB `@Transactional` boundaries (`LoanTransactionService` & `ReservationTransactionService`), 14-day default loans, `₹5`/day (`500` paise) overdue fines in `Asia/Kolkata`, fine settlement (`POST /api/loans/{id}/settle-fine`), max 3 active loans per student, and partial unique active-loan index.
- **Typo-Tolerant Java Search (`SearchService`)**: Case-insensitive alphanumeric normalization (`Locale.ROOT`), tiered ranking (`EXACT`, `PARTIAL`, `FUZZY`), length-bounded Optimal String Alignment Damerau-Levenshtein supporting adjacent transpositions (`<=2: 0`, `3..5: 1`, `>=6: 2`), all-token matching, disabled fuzzy ISBN matching, and pre-pagination Mongo filtering.
- **Explainable Recommendations (`RecommendationService`)**: Strategy pattern (`RecommendationStrategy`) switching between `PersonalizedRecommendation` (`+5` category/preference, `+3` top author, `+2` historical tag, `+1` top-10 popularity, awarded at most once each) and `PopularBookRecommendation` cold-start fallback, excluding archived, unavailable, and previously borrowed books.
- **Server-Computed Analytics (`AnalyticsService` & `AdminAnalyticsPage`)**: Seven consecutive `Asia/Kolkata` days with zero-filled gaps, category demand, top 5 borrowed titles (retaining archived historical titles), inventory reconciliation (`availableCopies`, `heldCopies`, `borrowedCopies`), and settled vs. unsettled assessed fines rendered with Recharts.

### Extended Workflows () & Packaging
- **Smart FIFO Reservations**: Unavailable-book reservation queues (`WAITING`, `READY`, `FULFILLED`, `CANCELLED`, `EXPIRED`), automatic 48-hour hold allocation upon copy return or ready cancellation, on-demand + `@Scheduled` hold expiration, and strict `totalCopies = availableCopies + activeLoans + readyHolds` invariant checks.
- **Controlled Loan Renewals**: Librarian-authorized single `+7`-day renewal (`POST /api/loans/{id}/renew`) restricted to active, non-overdue loans without competing student reservations.
- **Derived Notification Centre & Personal Reading Insights**: Student-scoped mutually exclusive `overdue:`/`due:` alerts and valid `ready:` alerts (`GET /api/notifications/me`), current-year completed loan counts (`GET /api/reading-insights/me`), and editable reading goals (`1–100`) / preferred categories (`PATCH /api/students/me/preferences`).
- **Persistent Light & Dark Editorial UI**: `DESIGN.md` warm ivory / deep forest green / muted ochre palette with bundled `@fontsource/inter` and `@fontsource/lora` fonts and accessible responsive layouts.
- **Single-JAR & Docker Readiness**: Multi-stage `Dockerfile` (Node 22 + JDK 21 + JRE 21 non-root) and Spring Boot static packaging serving React from the runnable JAR on port `PORT`.

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 21 target (`--release 21`), Spring Boot `4.1.3`, Spring Web MVC, Spring Security, Spring Data MongoDB, Jakarta Bean Validation |
| **Database** | MongoDB Atlas (`LibraCluster`, database `libra_db`, replica-set `@Transactional` + partial unique indexes) |
| **Frontend** | React `19`, Vite, React Router (`HashRouter`), Tailwind CSS v4, `shadcn/ui` JS patterns, Axios, Lucide React, Recharts, bundled Inter & Lora fonts |
| **Packaging & Ops** | Maven Wrapper (`mvnw` / `mvnw.cmd`), Multi-stage `Dockerfile` (Eclipse Temurin Java 21), `.dockerignore` |

---

## Repository Layout

```text
libra/
  Dockerfile                    # 3-stage Node 22 + JDK 21 + JRE 21 runtime image
  .dockerignore
  .env.example                  # Required environment variable names (no real values)
  DESIGN.md                     # Editorial design system and palette specification
  README.md
  backend/
    pom.xml                     # Spring Boot 4.1.3 parent, Java 21 release target
    mvnw / mvnw.cmd             # Maven Wrapper
    src/main/java/com/libra/    # Controllers, services, domain models, strategies, search, security, config
    src/main/resources/         # application.properties & application-prod.properties
    src/test/java/com/libra/    # 28 unit & MockMvc test suites (75 tests)
  frontend/
    package.json / package-lock.json
    vite.config.js              # Local /api -> http://localhost:8080 dev proxy
    src/                        # React pages, UI components, API client, contexts
  docs/                         # OOP, ARCHITECTURE, UML, API, DEMO, TESTING, DEPLOYMENT, VIVA_GUIDE, DECISIONS
```

---

## Local Development Setup

### Prerequisites
- JDK 21+ (compiled bytecode targets Java 21; local Windows workstation verified on Oracle JDK `26.0.2` with `JAVA_HOME` set explicitly)
- Node.js `22+` LTS & npm (`v26.14.0` / `npm 11.21.3` verified locally)
- Authorized MongoDB Atlas `MONGODB_URI` for live database execution (unit and MockMvc suites run offline without Atlas)

### 1. Environment Variables
Copy variable names from [`.env.example`](.env.example) into your shell session (never commit `.env` or secrets):

```powershell
$env:MONGODB_URI = "mongodb+srv://<USER>:<URL_ENCODED_PASSWORD>@<CLUSTER>/libra_db?retryWrites=true&w=majority"
$env:LIBRA_SEED_ENABLED = "false"   # Set true + seed passwords only on initial empty DB seed
```

### 2. Run Backend & Frontend (Development Mode)

```powershell
# Terminal 1 — Backend on :8080
Set-Location backend
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-26.0.2'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\mvnw.cmd spring-boot:run
```

```powershell
# Terminal 2 — Frontend on :5173 (proxies /api -> :8080)
Set-Location frontend
npm.cmd ci
npm.cmd run dev
```

Visit `http://localhost:5173` in a browser and check `GET /api/health` + `GET /api/health/db`.

### 3. Single-JAR Production Build (Local Verification)

```powershell
# Build React static bundle, copy into backend static resources, package JAR
Set-Location frontend
npm.cmd ci
npm.cmd run build

Set-Location ..\backend
$staticDir = 'src\main\resources\static'
if (Test-Path $staticDir) { Remove-Item -Recurse -Force $staticDir }
New-Item -ItemType Directory -Path $staticDir -Force | Out-Null
Copy-Item -Path ..\frontend\dist\* -Destination $staticDir -Recurse -Force

$env:JAVA_HOME = 'C:\Program Files\Java\jdk-26.0.2'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\mvnw.cmd -o "-Daether.syncContext.named.factory=noop" clean package
```

Run the single runnable JAR with `PORT=8080` and `MONGODB_URI` set (add `SPRING_PROFILES_ACTIVE=prod` only behind an HTTPS reverse proxy so `Secure` session cookies transmit cleanly).

---

## Verification Status Summary

- **Offline Java Verification (Verified)**: **75/75** unit and Spring MockMvc security/controller tests passing across **28** test suites (`BUILD SUCCESS`, `--release 21`, `major version: 65`).
- **Frontend Verification (Verified)**: `eslint .` (`0` errors) and `vite build` clean; **104** static assets verified inside `BOOT-INF/classes/static/` in `libra-0.0.1-SNAPSHOT.jar`.
- **Single-JAR Smoke Test (Verified Locally Without Atlas)**: Root `/`, `/index.html`, `/favicon.svg`, JS/CSS bundles return `200`, `/api/health` returns `200 UP`, `/api/health/db` returns `503 DATABASE_UNAVAILABLE`, unauthenticated `/api/nonexistent` returns `401 UNAUTHENTICATED` JSON, `prod` profile enforces `Secure; HttpOnly; SameSite=Lax` cookies and blocks `DemoPasswordResetRunner`.
- **Docker CLI Local Build (Skipped — Unavailable)**: `Dockerfile` and `.dockerignore` are authored and reviewed; local `docker build` was not executed because Docker CLI is not installed on the current Windows machine.
- **Live Atlas Integration & Browser E2E  (Pending / BLOCKED)**: Awaiting authorized `MONGODB_URI`, demo account credentials, and live HTTPS hosting provisioning. See [`docs/TESTING.md`](TESTING.md) and [`docs/.md`](.md).

---

## Key Documentation Index

- [`docs/OOP.md`](OOP.md) — Java OOP pillars, Strategy pattern, domain encapsulation, and code proof
- [`docs/ARCHITECTURE.md`](ARCHITECTURE.md) — System layers, MongoDB collections/indexes, security & transactions
- [`docs/UML.md`](UML.md) — Mermaid class, use-case, sequence, architecture, and reservation state diagrams
- [`docs/API.md`](API.md) — Complete REST contracts, DTO examples, and error codes
- [`docs/DEMO.md`](DEMO.md) — Student and librarian evaluation walkthroughs
- [`docs/TESTING.md`](TESTING.md) — Actual test runs and remaining live Atlas/browser checklist
- [`docs/VIVA_GUIDE.md`](VIVA_GUIDE.md) — 32 academic viva questions with exact answers + 5-minute demo script
- [`docs/DEPLOYMENT.md`](DEPLOYMENT.md) — Docker, single-JAR, MongoDB Atlas, HTTPS, health probes, and rollback

---

## Known Limitations

- Single-JVM `ReentrantLock` serialization (`CirculationCoordinator`) and bounded in-memory login throttling (`LoginRateLimiter`) assume a single backend service instance; horizontal multi-replica scaling would require externalizing locks and rate counters cleanly (e.g., Redis).
- HttpSession state is stored in JVM memory, so container restarts log active users out while all library records persist safely in MongoDB Atlas.
- Completed loan tracking (`ReadingInsightsService`) measures returned circulation records rather than self-reported book reading progress.
- Notifications are derived dynamically (`GET /api/notifications/me`) rather than dispatching external email, SMS, or push notifications.
