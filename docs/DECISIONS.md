# Libra — Architectural & Technical Decisions

This log records every environment adaptation, dependency pin, and clarification made during development.

---

## D-001: Installed JDK 26.0.2 Runtime with Java 21 Compilation Target

- **Context**: specifies Java 21 LTS, and the project requirement mandates Java 21 as the compilation target. Inspection of the local machine found Oracle JDK `26.0.2` installed at `C:\Program Files\Java\jdk-26.0.2`, no JDK 21 installation present, `JAVA_HOME` unset, and `PATH` pointing to `C:\Program Files\Common Files\Oracle\Java\javapath\java.exe` (which hangs inside the sandboxed terminal).
- **Decision**: Pin `<java.version>21</java.version>` and `<maven.compiler.release>21</maven.compiler.release>` in `backend/pom.xml` so compiled bytecode strictly targets Java 21, while executing Maven Wrapper (`.\mvnw.cmd`) and the local JVM with `JAVA_HOME=C:\Program Files\Java\jdk-26.0.2`.
- **Rationale**: Preserves strict Java 21 language/bytecode compliance for academic grading and deployment containers without requiring manual JDK downgrade on the developer workstation.

## D-002: Spring Boot 4.1.3 Modular Starters & MongoDB Property Prefix

- **Context**: Spring Boot `4.1.3` is specified in `the project specification`. `start.spring.io`'s metadata API uses ID `4.1.3.RELEASE`, whereas Maven Central publishes the parent POM under `<version>4.1.3</version>`. Spring Boot 4 also modularized web/test starters (`spring-boot-starter-webmvc`, `spring-boot-starter-webmvc-test`, `spring-boot-starter-security-test`), upgraded JSON processing to Jackson 3 (`tools.jackson.*`), moved `@WebMvcTest` to `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`, and changed the MongoDB URI property to `spring.mongodb.uri`.
- **Decision**: Pin `spring-boot-starter-parent` to `<version>4.1.3</version>` with Spring Boot 4 modular starter coordinates, Jackson 3 `JsonMapper`, and `spring.mongodb.uri`.

## D-003: Separation of Application Liveness (`/api/health`) and Database Connectivity (`/api/health/db`)

- **Context**: specifies `GET /api/health` performing a safe database ping (`503` if unavailable), whereas the the system deliverable explicitly calls for a minimal public health-check API plus a separate database connectivity check that does not expose credentials or sensitive configuration. Also, `MONGODB_URI` is not yet configured locally.
- **Decision**: Provide both endpoints:
  - `GET /api/health`: Public application liveness check returning `200 OK` `{ "status": "UP", "service": "libra-backend" }`.
  - `GET /api/health/db`: Public, credential-safe database readiness check that verifies `MONGODB_URI` is configured and runs a MongoDB `{ ping: 1 }` command, returning `200 OK` `{ "status": "UP", "database": "reachable" }` or `503 Service Unavailable` `{ "status": "DOWN", "database": "unreachable", "code": "DATABASE_UNAVAILABLE", "message": "..." }` without leaking URIs, cluster names, credentials, or stack traces.
- **Startup Safety**: Configure `spring.mongodb.uri=${MONGODB_URI:mongodb://unconfigured.invalid:27017/libra_db?serverSelectionTimeoutMS=2000&connectTimeoutMS=2000}` ONLY as a syntax-valid fallback when `MONGODB_URI` is absent, while `MongoDatabaseHealthProbe` (implementing `DatabaseHealthProbe`) inspects `spring.mongodb.uri` for blank values or the `unconfigured.invalid` sentinel before executing a ping. This returns `503` immediately in unconfigured local setups instead of silently querying an unintended local MongoDB instance or crashing Spring context startup before `/api/health` can respond. `MongoIndexInitializer` likewise skips index creation when `MONGODB_URI` is unconfigured and `libra.seed.enabled=false`, while `DemoDataInitializer` fails fast if `libra.seed.enabled=true` without a real `MONGODB_URI` and valid seed passwords.

## D-004: Atlas Database Naming (`libra_db`)

- **Context**: uses `libra_dev` / `libra_demo` in sample URIs, while the provisioned Atlas cluster `LibraCluster` uses database `libra_db`.
- **Decision**: Standardize `.env.example` and documentation on `libra_db` on `LibraCluster`.

## D-005: Design Palette, Fonts & shadcn/ui JS Alignment

- **Context**: lists suggested tokens (`#F7F6F1`, `#245B47`) and marks `shadcn/ui` optional. The project design brief explicitly mandates `#F7F6F2` warm off-white background, `#263F35` deep forest green primary, `#B68D57` muted ochre accent, `#202622` ink typography, `Inter` + `Lora` fonts, and `shadcn/ui` components compatible with React + JavaScript.
- **Decision**: Standardize `DESIGN.md` and `frontend/src/index.css` on the `#F7F6F2` / `#263F35` / `#B68D57` / `#202622` editorial palette, bundle `@fontsource/inter` and `@fontsource/lora` locally (avoiding external CDN flakiness), and structure `frontend/src/components/ui/` using `shadcn/ui` JS conventions (`components.json` with `tsx: false`, `jsconfig.json`, `tailwindcss` v4 + `@tailwindcss/vite`, `clsx`, `tailwind-merge`, `class-variance-authority`).

## D-006: Windows PowerShell `npm.cmd` Invocation

- **Context**: Local Windows PowerShell execution policy blocks `npm.ps1` (`UnauthorizedAccess`).
- **Decision**: Document and execute `npm.cmd` / `npx.cmd` when running npm commands from PowerShell.

## D-007: Mockito JVM Agent Configuration in `maven-surefire-plugin`

- **Context**: Running JUnit/Mockito tests on JDK 26 triggers Mockito's dynamic self-attach deprecation warning (`self-attaching to enable the inline-mock-maker`), which can also stall inside restricted environments.
- **Decision**: Configure `maven-surefire-plugin` in `backend/pom.xml` with `-javaagent:${settings.localRepository}/org/mockito/mockito-core/${mockito.version}/mockito-core-${mockito.version}.jar` (using the Spring Boot BOM-managed `${mockito.version}`).
- **Rationale**: Eliminates self-attach warnings, ensures clean execution on JDK 21–26+, and keeps Maven offline/sandbox test runs fast and deterministic.

## D-008: Domain Mapping, Date Serialization, and Cover Fallbacks

- **Context**: specifies `ShelfLocation` composition inside `Book`, top-level `floor`/`rack`/`shelf` JSON fields in `BookResponse`, ISO `YYYY-MM-DD` `LocalDate` persistence in MongoDB, and optional HTTPS book cover URLs with local fallbacks.
- **Decision**:
  - Persist `ShelfLocation` as a nested value object inside `Book` in MongoDB while flattening `floor`, `rack`, and `shelf` onto `BookResponse` and `CreateBookRequest`/`UpdateBookRequest` DTOs.
  - Register explicit `LocalDate` ↔ `String` (`ISO_LOCAL_DATE`) MongoDB converters in `MongoConfig` so all calendar dates persist deterministically without timezone shifts.
  - Configure `DemoDataInitializer` with verified HTTPS Open Library ISBN cover URLs (`?default=false`) for recognizable classic/technical titles and `null` otherwise; React's `BookCover` component renders an original typographic category jacket whenever `coverUrl` is absent or fails to load.

## D-009: Atlas Authentication & JDK 26 TLS Compatibility

- **Context**: Live Atlas diagnostics against `<cluster-host>.mongodb.net` (`libra_db`, user `libra_app`) revealed two root causes for startup failures:
  1. A local Windows startup script forced `&authMechanism=SCRAM-SHA-256`, which Atlas rejected with `error 8000 (AtlasError): bad auth : authentication failed`, whereas default SCRAM negotiation (`mongodb+srv://...` without `authMechanism=SCRAM-SHA-256`) authenticated cleanly with the same DPAPI-stored credential.
  2. On Oracle JDK `26.0.2`, TLS 1.3's default post-quantum `X25519MLKEM768` key exchange intermittently triggered `SSLException: Received fatal alert: internal_error` from Atlas shard proxies (`shard-00-00` / `shard-00-02`).
- **Decision**:
  - Remove `&authMechanism=SCRAM-SHA-256` from `local startup script` and unset conflicting `SPRING_MONGODB_URI` / `SPRING_DATA_MONGODB_URI` environment variables before constructing `MONGODB_URI`.
  - Default `jdk.tls.namedGroups` to `x25519,secp256r1,secp384r1` at JVM startup in `LibraApplication.main` (when not explicitly overridden) and pass `-Dspring-boot.run.jvmArguments=-Djdk.tls.namedGroups=x25519,secp256r1,secp384r1` in `start-backend.ps1`.
- **Rationale**: Eliminates Atlas `error 8000` auth failures and intermittent JDK 26 TLS handshake alerts while preserving full TLS 1.3 transport security and standard driver authentication.

## D-010: Fine Settlement & Circulation Summary Endpoints

- **Context**: specifies tracking assessed fines (`finalFinePaise`) cleanly without payment gateway processing, and reserves full analytics (7-day borrowing trend + top 5 titles)  `/api/analytics`. the system additionally requires fine settlement tracking and live circulation metrics on dashboards.
- **Decision**:
  - Add `fineSettled`, `fineSettledAt`, and `fineSettledBy` fields on `Loan`, initialized to `fineSettled = (finalFinePaise == 0)` upon return and updated transactionally via `POST /api/loans/{id}/settle-fine` (`LIBRARIAN` + CSRF).
  - Add lightweight `GET /api/loans/summary` (`LIBRARIAN`) alongside `GET /api/student/dashboard` (`STUDENT`) so dashboards display real MongoDB-backed circulation and fine totals directly while keeping full `/api/analytics` and `/api/recommendations` cleanly modularized.
  - Route `BookService.adjustStock` and `BookService.archiveBook` through `CirculationCoordinator` -> `LoanTransactionService` alongside `issueBook`, `returnBook`, and `settleFine` so one shared `ReentrantLock` serializes all stock- and loan-mutating transactions cleanly.

## D-011: Quote Surefire Mockito `-javaagent` Path for User Directories Containing Spaces

- **Context**: Running `.\mvnw.cmd clean package` on Windows workstations (`<USER_HOME>\.m2\...`) failed at `maven-surefire-plugin` forked JVM startup (`agent library failed Agent_OnLoad: instrument` / `Process Exit Code: 1`) because the unquoted `-javaagent:${settings.localRepository}/...` argument from D-007 split at the space in the user profile path.
- **Decision**: Wrap the Surefire `-javaagent` JVM argument in double quotes in `backend/pom.xml` (`"-javaagent:${settings.localRepository}/org/mockito/mockito-core/${mockito.version}/mockito-core-${mockito.version}.jar"`).
- **Rationale**: Preserves D-007's explicit Mockito agent configuration across Windows and Unix paths containing spaces without changing dependencies or skipping tests.

## D-012: Search Ranking, Recommendation Profiling & Analytics Reconciliations

- **Context**: Libra provides explainable Java recommendations (`GET /api/recommendations`), typo-tolerant catalogue search (`GET /api/books`), and librarian analytics (`GET /api/analytics`) on top of the circulation model.
- **Decision**:
  - **Typo-Tolerant Search (`SearchService`)**: Normalize text to lowercase alphanumeric tokens, classify `EXACT` / `PARTIAL` / `FUZZY`, bound Optimal String Alignment Damerau-Levenshtein (handling adjacent transpositions as cost 1) by token length (`<=2`: `0`, `3..5`: `1`, `>=6`: `2`), require every query token to match, disable fuzzy matching on ISBN/numeric queries, and apply category/availability/archive Mongo filters before ranking and `PaginationSupport.slice(...)` so totals and pages remain exact.
  - **Explainable Recommendations (`RecommendationService`, `PersonalizedRecommendation`, `PopularBookRecommendation`)**: Batch-load `books` and `loans` cleanly without N+1 queries; include archived titles only when building a student's historical category/author/tag profile while strictly excluding archived, zero-available, and previously borrowed books from candidates; apply exact `+5/+3/+2/+1` capped weights once per category/popularity/author/tag signal with cold-start fallback when the student lacks both loan history and `preferredCategories`.
  - **Librarian Analytics (`AnalyticsService` & `AnalyticsResponse`)**: Compute all metrics server-side using `FineCalculator.today()` (`Asia/Kolkata`): 7 consecutive zero-filled calendar days oldest-first, all-time category demand (`CategoryDemandPoint`), top 5 borrowed titles (`TopBookStat` preserving archived books' metadata and historical loans), and settled vs. unsettled assessed fines across returned loans; render consistently on both `LibrarianDashboardPage` and `/admin/analytics` (`AdminAnalyticsPage` + `AnalyticsCharts`).
- **Rationale**: Preserves deterministic Java business rules, authentic Strategy polymorphism without Lombok or N+1 queries, truthful cold-start/explanation behavior, and exact backward compatibility with existing DTO contracts.

## D-013: Reservation Invariant, Coordinator Serialization & Theme Architecture

- **Context**: Smart FIFO reservations (`Reservation`), 7-day loan renewals, derived in-app notifications (`NotificationService`), personal completed-loan insights (`ReadingInsightsService`, `PATCH /api/students/me/preferences`), and persistent light/dark editorial themes integrate cleanly without breaking earlier contracts.
- **Decision**:
  - **Reservation Queue & Inventory Invariant (`ReservationAllocationSupport`, `ReservationTransactionService`, `LoanTransactionService`)**: Enforce `totalCopies = availableCopies + activeLoans + readyHolds` across issue, return, stock adjustment, archiving, cancellation, and 48-hour expiration. Run all queue expiration and allocation mutations exclusively inside `CirculationCoordinator`'s shared fair `ReentrantLock` and Spring Data MongoDB `@Transactional` boundaries (`LoanTransactionService` and `ReservationTransactionService`), with conditional Mongo atomic updates and `ReservationMaintenanceScheduler` delegating to the same coordinator method. Add a 15-arg compatibility constructor alongside `heldCopies` in `AnalyticsResponse` so earlier analytics consumers stay compatible.
  - **Loan Renewals**: `Loan.renew(...)` enforces active status, max 1 renewal (`+7` days from `dueDate`), not overdue in `Asia/Kolkata`, and `LoanTransactionService.renewLoan(...)` rejects renewal when another student holds a `WAITING` or `READY` reservation after first expiring any stale holds.
  - **Derived Notifications & Self-Preferences Security**: `NotificationService` derives alerts dynamically with stable `overdue:` / `due:` / `ready:` IDs (no database collection) while React handles session-only dismissal in `sessionStorage`. `SecurityConfig` explicitly matches `PATCH /api/students/me/preferences` (`STUDENT` + CSRF) ahead of `/api/students/**` (`LIBRARIAN`).
  - **Persistent Light/Dark Editorial Theme**: Pre-hydration `<head>` script + `ThemeContext` (`localStorage` key `libra-theme`) synchronize `[data-theme="dark"]` editorial dark tokens in `index.css` and dynamic Recharts palettes in `AnalyticsCharts.jsx`, keeping `DESIGN.md` typography and forest-green / ochre contrast intact without rewriting page component layouts.
- **Rationale**: Avoids `@Transactional` self-invocation, prevents race conditions between circulation and waiting queues, and preserves all core circulation API and test contracts across concurrent reservation flows.

## D-014: Bounded Login Rate Limiting, Single-JAR Static Packaging & Production Guardrails

- **Context**: Production hardening secures the application against login brute-force attacks (Section 10), packages the React SPA cleanly inside the Spring Boot executable JAR with multi-stage Java 21 Docker support, and locks down automatic seeding/password resets in production (`application-prod.properties`).
- **Decision**:
  - **Login Throttling (`LoginRateLimiter`, `LoginRateLimitFilter`, `SecurityConfig`)**: Register `LoginRateLimitFilter` before `UsernamePasswordAuthenticationFilter` (so `CsrfFilter` validates tokens first) enforcing bounded LRU `LinkedHashMap` sliding windows (`maxTrackedEntries = 4096`, `window = 300s`, `maxAttemptsPerAccount = 5`, `maxAttemptsPerIp = 15`). Key IP buckets from `request.getRemoteAddr()` paired safely with Spring Boot `server.forward-headers-strategy=framework` rather than manually parsing spoofable client headers. Return `429 RATE_LIMITED` with `Retry-After`, clear the per-account bucket on valid sign-in while preserving IP throttling against multi-account abuse, and auto-expire windows via injected `Clock` without permanent lockouts.
  - **Production Profile Guards**: Set `libra.seed.enabled=false`, `libra.demo-password-reset=false`, `server.servlet.session.cookie.http-only=true`, `same-site=lax`, `secure=true`, and `timeout=30m` in `application-prod.properties`, and annotate `DemoPasswordResetRunner` with `@Profile("!prod")` so password resets cannot execute under `prod`.
  - **Single-JAR & Docker Packaging**: Ignore `backend/src/main/resources/static/` in `.gitignore` while building the runnable JAR with copied `frontend/dist/*` resources (`BOOT-INF/classes/static/`), retaining `HashRouter` + same-origin `/api` paths, and provide a 3-stage `Dockerfile` (`node:22-alpine`, `eclipse-temurin:21-jdk`, non-root `eclipse-temurin:21-jre`) + `.dockerignore`.
- **Rationale**: Protects public login endpoints cleanly without introducing external infrastructure or breaking single-node MockMvc slices, keeps generated static bundles out of Git source history, and guarantees Java 21 (`major version: 65`) runtime compatibility.

## D-015: Live Atlas Integration, Isolated Test Database & Publication Cleanup Gate (2026-12-17)

- **Context**: Integrating teammate fork `feat/libra-completion` (`6fee208d27bde3552ec0515a2c236e841f6d5e52`) on `integration/final-acceptance` required verifying real MongoDB Atlas transactions, partial unique indexes, concurrency invariants, authenticated desktop/mobile light/dark UI, and single-JAR packaging without risking populated `libra_db` demonstration data, under recurring ISP/CGNAT IP rotations.
- **Decisions**:
  - **Isolated `libra_test` Acceptance Partitioning**: Use `libra_db` for non-destructive / reversible UI & analytics checks (`users=13, books=45, loans=61, reservations=0`) and run destructive transaction-rollback, concurrency, 48-hour expiry, fine-settlement, and mutating modal browser checks strictly against isolated `libra_test` fixtures, verifying `totalCopies == availableCopies + activeLoans + readyReservationHolds` and returning `libra_test` to `0` documents afterward.
  - **Temporary Network Access Exception & Local IP Diagnostics**: After CGNAT IP rotations interrupted live verification repeatedly, an explicit temporary `0.0.0.0/0` IP access rule was authorized strictly for acceptance, while the optional `%LOCALAPPDATA%\Libra\sync-atlas-ip.ps1` utility remains local/outside Git (`atlas-admin.xml` unconfigured fallback is non-blocking `-CheckOnly` diagnostics). Verified that transient DNS64/IPv6 NAT64 routing earlier was ISP-specific, not an application requirement. Removing temporary `0.0.0.0/0` is recorded as a mandatory pre-deployment security gate.
- **Rationale**: Preserves live database integrity, keeps automation and local security policies cleanly outside the codebase, and prevents accidental public publication of internal development workspace instructions.
