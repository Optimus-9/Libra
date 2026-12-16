# Libra — Testing Report & Live Integration Checklist

## 1. Verified Automated & Offline Checks (Last Run: 2026-12-16)

All offline compilation, unit tests, MockMvc security/controller suites, frontend lint/build, single-JAR asset embedding, and HTTP packaging smoke checks passed after final code edits on branch `feat/libra-completion`:

| Verification Suite / Check | Scope & Conditions | Observed Result |
|---|---|---|
| **Java 21 Bytecode Compilation** (`.\mvnw.cmd -o clean package`) | Oracle JDK `26.0.2`, `--release 21` verified via `javap -v` (`major version: 65`) | **PASS** — 103 main & 28 test Java files compiled |
| **Backend Unit & MockMvc Suite** (`.\mvnw.cmd -o "-Daether.syncContext.named.factory=noop" clean test` & `clean package`) | 28 JUnit/Mockito/`@WebMvcTest` suites with mocked repositories (`MONGODB_URI` omitted) | **PASS** — **75/75 tests passed** (`0` failures, `0` errors, `0` skipped) |
| **Frontend Static Lint** (`npm.cmd run lint`) | ESLint across all `.js`/`.jsx` files in `frontend/src` | **PASS** — `0` errors, `0` warnings |
| **Frontend Production Bundle** (`npm.cmd run build`) | Vite `8.4.4` production build + bundled `@fontsource/inter` & `@fontsource/lora` | **PASS** — `2953` modules transformed (`dist/assets/index-B40PGv5b.js` `934.90 kB`, `index-joKnmgUJ.css` `56.88 kB`) |
| **Single-JAR Asset Embedding** (`jar tf backend\target\libra-0.0.1-SNAPSHOT.jar`) | Frontend `dist/*` copied into `backend/src/main/resources/static/` | **PASS** — `104` entries under `BOOT-INF/classes/static/` (`index.html`, `favicon.svg`, `assets/*`) |
| **Local Single-JAR HTTP Smoke Test** (default profile, port `18089`) | Launched packaged JAR locally without Atlas (`Stop-Process` in `finally`) | **PASS** — `/` `200`, `/index.html` `200`, `/favicon.svg` `200`, JS/CSS `200`, `/api/health` `200 UP`, `/api/auth/csrf` `200`, `/api/health/db` `503 DATABASE_UNAVAILABLE`, `/api/nonexistent` `401 UNAUTHENTICATED` JSON, CSRF-less login `403 CSRF_INVALID` |
| **Local Single-JAR `prod` Profile Smoke Test** (`port 18090`, `LIBRA_DEMO_PASSWORD_RESET=true`) | Launched packaged JAR under `--spring.profiles.active=prod` | **PASS** — `200 UP`, `@Profile("!prod")` blocked `DemoPasswordResetRunner`, `JSESSIONID` cookie issued with `Secure; HttpOnly; SameSite=Lax` |
| **Docker Multi-Stage Image Build** (`docker build`) | Checked `docker --version` on Windows workstation | **SKIPPED (Unavailable)** — Docker CLI is not installed on this machine |

---

## 2. Test Coverage by Functional Domain

- **Security, CSRF & Throttling**: `AuthControllerTest`, `LoginRateLimiterTest`, `HealthControllerTest` (`UNAUTHENTICATED`, `INVALID_CREDENTIALS`, `CSRF_INVALID`, `RATE_LIMITED` + `Retry-After`, inactive account `401`, missing API route `404` JSON, no password hash or secret leakage).
- **Domain OOP & Policy**: `DomainModelTest` (`Student`/`Librarian` polymorphism, `ShelfLocation` immutability, `Book` stock/tag/URL/archive invariants, `Loan` return/renewal/fine state, `PasswordPolicy`), `FineCalculatorTest` (`Asia/Kolkata` boundaries).
- **Search & Recommendations**: `SearchServiceTest` (`EXACT`/`PARTIAL`/`FUZZY` ranking, `"Pythn Programing"`, `"Algrithms"`, `"Jvaa"`, no fuzzy ISBN, length thresholds `0/1/2`, limit overload), `BookServiceTest` (filters before ranking/pagination), `RecommendationServiceTest` (`PersonalizedRecommendation` `+5/+3/+2/+1` capping, cold-start fallback, archived exclusion, deterministic ties).
- **Circulation, Reservations, Insights & Analytics**: `LoanTransactionServiceTest`, `LoanQueryServiceTest`, `ReservationServiceTest` (FIFO allocation, 48h hold expiration & reallocation, invariant preservation, coordinator serialization thread race), `AnalyticsServiceTest` (7-day zero-fill, archived historical loans, ready-hold reconciliation), `NotificationServiceTest`, `ReadingInsightsServiceTest`, `DemoDataInitializerTest`, `DemoPasswordResetRunnerTest`, plus controller tests for every REST controller (`BookControllerTest`, `MemberServiceTest`/`StudentControllerTest`, `LoanControllerTest`, `StudentDashboardControllerTest`, `RecommendationControllerTest`, `AnalyticsControllerTest`, `ReservationControllerTest`, `NotificationControllerTest`, `ReadingInsightsControllerTest`).

---

## 3. Outstanding Live Integration & Deployment Checklist (BLOCKED Until Teammate Completes Atlas Access)

Mocked repository/service tests cannot verify real MongoDB Atlas replica-set transactions, partial unique indexes, TLS handshakes, or live authenticated UI rendering. Complete all items below once authorized credentials exist:

- [ ] **Atlas Network & Credentials**: Configure `MONGODB_URI` for `LibraCluster` (`libra_db` or dedicated dev DB), allowlist current IP, verify `GET /api/health/db` returns `200 UP`.
- [ ] **Index & Idempotent Seed Verification**: Verify `MongoIndexInitializer` creates all 13 indexes across `users`, `books`, `loans`, `reservations` (including `loan_active_unique_idx` and `reservation_active_unique_idx`).
- [ ] **Live Login & Rate-Limit Verification**: Sign in via browser/curl as `student@example.test` and `librarian@example.test`, confirm `JSESSIONID` + CSRF flow and `429 RATE_LIMITED` expiration cleanly.
- [ ] **Real Replica-Set Transaction & Concurrency Tests**: Test concurrent 1-copy issue (`[201, 409]`), reservation queue FIFO allocation on return, 48h hold expiration & reallocation, loan renewal conflict when another student holds a reservation, and rollback on invariant failure.
- [ ] **the system Live Browser E2E Check**: Inspect desktop (`1440px`) and mobile (`375px`) pages across light and dark modes (zero console errors, clean Recharts rendering, typo search `"Similar matches"`, recommendation reasons, notifications dismissal, reading insights update).
- [ ] **Docker & Production Host Verification (Optional Deploy)**: Build Docker image (`docker build -t libra:local .`), run container with HTTPS proxy termination, verify `/api/health`, `/api/health/db`, `Secure` cookies, and static serving from `libra.jar`.
