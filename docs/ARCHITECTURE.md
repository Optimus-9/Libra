# Libra — System Architecture

## 1. High-Level Layers & Request Flow

Libra follows a clean layered architecture in which Java is authoritative for all business rules, security, persistence, and intelligent algorithms:

1. **Presentation Layer (`frontend/`)**:
   - React 19 SPA using `HashRouter` (eliminating catch-all HTML rewrite ambiguity in single-JAR hosting), Tailwind CSS v4 editorial theme (`#F7F6F2` ivory / `#263F35` forest green / `#B68D57` ochre + persistent `[data-theme="dark"]` palette), Recharts data visualizations, and Axios (`baseURL: '/api'`, `withCredentials: true`).
2. **Security Filter Chain (`com.libra.security`)**:
   - `CsrfFilter`: Enforces session-backed CSRF tokens (`X-CSRF-TOKEN`) on mutating requests (`POST`, `PUT`, `PATCH`, `DELETE`). Token issued via `GET /api/auth/csrf` with `Cache-Control: no-store`.
   - `LoginRateLimitFilter` + `LoginRateLimiter`: Runs before `UsernamePasswordAuthenticationFilter` on `POST /api/auth/login` (after CSRF verification). Enforces bounded expiring in-memory counters keyed by client IP (`15` failed attempts / `300s`) and normalized email (`5` failed attempts / `300s`), returning `429 RATE_LIMITED` + `Retry-After` before invoking `BCryptPasswordEncoder` or Mongo queries. Uses `request.getRemoteAddr()` safely paired with `server.forward-headers-strategy=framework` in `prod`.
   - `HttpSession` + `BCryptPasswordEncoder` + `MongoUserDetailsService` (`LibraUserPrincipal` checks `user.isActive()` in `isEnabled()`).
   - Explicit request matchers enforce `STUDENT` vs `LIBRARIAN` roles; JSON `RestAuthenticationEntryPoint` (`401`) and `RestAccessDeniedHandler` (`403`) prevent HTML login redirects on `/api/**`.
3. **Web / Controller Layer (`com.libra.controller`)**:
   - Thin REST controllers (`HealthController`, `AuthController`, `BookController`, `StudentController`, `StudentDashboardController`, `LoanController`, `ReservationController`, `NotificationController`, `ReadingInsightsController`, `RecommendationController`, `AnalyticsController`) accepting validated Bean DTOs (`@Valid`) and delegating immediately to services.
4. **Business Logic & Coordinator Layer (`com.libra.service`, `recommendation`, `search`)**:
   - `CirculationCoordinator` wraps all inventory, loan, and reservation write operations inside a single fair `ReentrantLock(true)` held around Spring `@Transactional` boundaries (`LoanTransactionService` and `ReservationTransactionService`).
   - Deterministic intelligent services (`SearchService`, `RecommendationService`, `AnalyticsService`, `NotificationService`, `ReadingInsightsService`) batch-load entities in Java without external ML services or N+1 query loops.
5. **Persistence Layer (`com.libra.repository` & `com.libra.config`)**:
   - Spring Data MongoDB repositories and `MongoTemplate` targeting MongoDB Atlas (`libra_db`), `MongoTransactionManager` for multi-document ACID transactions on replica sets, and explicit `LocalDate <-> String` (`YYYY-MM-DD`) converters in `MongoConfig`.

---

## 2. Database Schema & Indexes (`MongoIndexInitializer`)

Indexes are created idempotently on startup (`@Order(1)` in `MongoIndexInitializer`) whenever `MONGODB_URI` is configured:

| Collection | Model Class | Key Indexes (`MongoIndexInitializer`) | Key Constraints / Notes |
|---|---|---|---|
| `users` | `User` | `email_unique` (`email` asc, unique)<br>`student_code_unique` (`studentCode` asc, unique partial where string)<br>`role_name_idx` (`role`, `name`) | Stores `passwordHash`, `role`, `active`, `preferredCategories`, `readingGoal`; mapped via `toDomainMember()` to `Student`/`Librarian` |
| `books` | `Book` | `isbn_unique` (`isbn` asc, unique partial where string)<br>`archived_category_title_idx` (`archived`, `category`, `title`)<br>`archived_available_idx` (`archived`, `availableCopies`) | Embeds `ShelfLocation` value object (`floor`, `rack`, `shelf`); soft archived only when zero allocated loans/holds remain |
| `loans` | `Loan` | `loan_student_status_idx` (`studentId`, `status`)<br>`loan_book_status_idx` (`bookId`, `status`)<br>`loan_issue_date_idx` (`issueDate` desc)<br>`loan_active_unique_idx` (`studentId`, `bookId`, partial unique where `status == "ACTIVE"`) | Calendar `issueDate`, `dueDate`, `returnDate` stored as `ISO_LOCAL_DATE` strings (`Asia/Kolkata`); `renewalCount` bounded at `1` |
| `reservations` | `Reservation` | `reservation_book_queue_idx` (`bookId`, `status`, `createdAt`, `_id`)<br>`reservation_student_status_idx` (`studentId`, `status`)<br>`reservation_active_unique_idx` (`studentId`, `bookId`, partial unique where `status` in `["WAITING", "READY"]`) | FIFO ordering by `(createdAt asc, id asc)`; `readyUntil` tracks 48h pickup deadline |

---

## 3. Transaction Boundaries & Inventory Invariants

### Why Both `ReentrantLock` and `MongoTransactionManager`?
- **Inside `@Transactional` (`LoanTransactionService` & `ReservationTransactionService`)**: MongoDB multi-document transactions ensure stock updates (`Book`), `Loan` creation/return/renewal, and `Reservation` hold transitions (`WAITING -> READY`, `READY -> FULFILLED/EXPIRED/CANCELLED`) either commit together atomically or roll back on error.
- **Outside `@Transactional` (`CirculationCoordinator`)**: A fair JVM lock serializes concurrent threads *before* transactions open so concurrent callers do not contend on optimistic document lock aborts inside the same JVM, while conditional atomic `mongoTemplate.updateFirst(...)` predicates provide an extra database-level guard against stale state.
- **Self-Invocation Avoidance**: `CirculationCoordinator`, `LoanTransactionService`, and `ReservationTransactionService` are separate Spring beans, ensuring Spring AOP `@Transactional` proxies always intercept transactional methods cleanly.

### Inventory Invariant (`ReservationAllocationSupport.verifyBookInvariant`)
After every issue, return, reservation creation, hold cancellation, hold expiration, or stock adjustment:
```text
availableCopies >= 0
totalCopies >= 0
availableCopies + count(ACTIVE loans for book) + count(READY holds for book) == totalCopies
```
Any mismatch throws `ConflictException("STOCK_CONFLICT", ...)`, triggering a clean `409` response and transaction rollback on live replica sets.

---

## 4. Development vs. Single-JAR Production Architecture

- **Local Development**:
  - Vite dev server runs on `http://localhost:5173` and proxies `/api/**` to Spring Boot on `http://localhost:8080`.
  - Session cookies use `server.servlet.session.cookie.secure=false` cleanly on localhost HTTP.
- **Single-JAR Production (`application-prod.properties` & `Dockerfile`)**:
  - Vite builds static assets into `frontend/dist`, which are copied into `src/main/resources/static/` during JAR packaging.
  - Spring Boot serves `/`, `/index.html`, `/assets/**`, and `/favicon.svg` on port `${PORT:8080}` while serving JSON under `/api/**` on the same origin.
  - `HashRouter` keeps browser navigation in URL fragments (`/#/...`) so refreshes hit `GET /` and API misses return JSON `401`/`404` instead of HTML fallbacks.
  - `application-prod.properties` activates `server.forward-headers-strategy=framework`, `server.address=0.0.0.0`, `server.servlet.session.cookie.secure=true`, `libra.seed.enabled=false`, and `libra.demo-password-reset=false` (`DemoPasswordResetRunner` additionally carries `@Profile("!prod")`).
