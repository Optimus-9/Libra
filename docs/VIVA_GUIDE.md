# Libra — Academic Viva Preparation & 5-Minute Demo Script

## Part A — 5-Minute Structured Presentation & Demo Script

1. **0:00–0:45 — Problem Statement & Tech Architecture**:
   - Introduce Libra as a Java 21 / Spring Boot 4.1.3 / MongoDB Atlas / React 19 library system where React handles UI only and all business rules, security, circulation transactions, search, recommendations, and analytics live in Java (`com.libra.*`).
   - Show the high-level architecture diagram in [`docs/UML.md`](./UML.md) and production single-JAR packaging.
2. **0:45–1:45 — Object-Oriented Design Proof (`docs/OOP.md`)**:
   - Explain why `User` is persisted as a flat Mongo document while `toDomainMember()` instantiates `Student` or `Librarian` subclasses extending abstract `LibraryMember`.
   - Show encapsulation inside `Book` (`checkoutCopy`, `adjustStock`, `ShelfLocation` composition) and `Loan` (`markReturned`, `renew`, `settleFine`), plus the Strategy pattern (`RecommendationStrategy`, `PersonalizedRecommendation`, `PopularBookRecommendation`).
3. **1:45–2:45 — Student Flow & Intelligent Java Features**:
   - Sign in as Student (`student@example.test`), point out `#/` HashRouter session cookie + CSRF header.
   - Show **Dashboard** (`Recommended for you` with deterministic `+5/+3/+2/+1` explanations), demonstrate typo search `"Pythn Programing"` & `"Jvaa"` (`SearchService` OSA Damerau-Levenshtein), and place/cancel a reservation on an unavailable title + view derived notifications & reading insights.
4. **2:45–4:00 — Librarian Circulation, FIFO Allocation & Analytics**:
   - Sign in as Librarian (`librarian@example.test`), issue and renew (`+7` days) a loan, return an overdue book to trigger `₹5/day` fine assessment (`Asia/Kolkata`) and automatic `WAITING -> READY` FIFO hold allocation, settle the fine, and inspect `/#/admin/analytics` 7-day trend and archived historical title retention.
5. **4:00–5:00 — Verification, Security & Honest Engineering Constraints**:
   - Highlight session security, `LoginRateLimiter` (`429 RATE_LIMITED`), `CirculationCoordinator` lock + `@Transactional` invariant (`totalCopies = availableCopies + activeLoans + readyHolds`), 75 passing Java tests, and explain single-instance JVM locking vs multi-node Redis scaling.

---

## Part B — 32 Likely Viva Questions & Exact Answers

1. **Why is business logic written strictly in Java instead of React or Node.js?**
   React runs in the untrusted user browser, so prices, fines, loan limits, authorization checks, and stock invariants enforced only in JavaScript could be bypassed via devtools or `curl`. Authoritative Java services validate every rule before persistence.
2. **Why did you avoid Lombok in Java entities and services?**
   Explicit constructors, validation guards, defensive list copies, and domain mutation methods make encapsulation, constructor injection, and OO invariants directly readable to evaluators without annotation-generated hidden code.
3. **How are the four pillars of OOP demonstrated in Libra?**
   Encapsulation (`private` fields + controlled mutation methods in `Book`, `Loan`, `Reservation`, `ShelfLocation`), Abstraction (`LibraryMember`, `RecommendationStrategy`, `DatabaseHealthProbe`, `MongoRepository`), Inheritance (`Student` and `Librarian` extending `LibraryMember`), and Polymorphism (`canBorrow()`/`canManageInventory()` overrides plus `RecommendationStrategy.recommend(...)` dispatch and overloaded `search`/`recommendForStudent` methods).
4. **Why persist a flat `User` document and map via `toDomainMember()` instead of polymorphic Mongo inheritance?**
   Mapping a flat `User` document avoids fragile Spring Data type-discriminator bugs and schema migrations while still letting domain logic instantiate strongly-typed `Student` or `Librarian` objects cleanly.
5. **How is composition used cleanly in `Book`?**
   `Book` composes an immutable `ShelfLocation` value object (`floor`, `rack`, `shelf`) validating non-blank coordinates and providing `formatCoordinates()`, rather than inheritance since a book *has a* shelf location cleanly.
6. **How does the Strategy pattern work in Libra's recommendation engine?**
   `RecommendationService` selects either `PersonalizedRecommendation` (when prior loans or explicit preferred categories exist) or `PopularBookRecommendation` (cold start) behind the single `RecommendationStrategy` interface.
7. **How are personalized recommendations scored and explained?**
   Candidates exclude archived titles, `availableCopies == 0`, and previously borrowed titles. Eligible titles earn `+5` (top borrowed category or saved preference), `+3` (top author), `+2` (normalized tag match), and `+1` (top-10 popular title with >=1 loan), each once. Every point adds a plain-English reason string.
8. **Why do you include archived books when profiling history, but never recommend them?**
   Students' past borrowing of now-retired editions still accurately reflects their subject/author interests, while recommending an archived title would point students to a non-borrowable book.
9. **How does cold-start fallback work?**
   If a student has zero loans and zero `preferredCategories`, `RecommendationService` delegates to `PopularBookRecommendation`, ranking eligible books by all-time loan count descending, then newest created, then ID.
10. **What prevents N+1 database queries in recommendations and analytics?**
    `RecommendationService` and `AnalyticsService` batch-load books, loans, and users into `Map<String, ...>` structures in Java instead of executing queries inside loops over each candidate or loan.
11. **How does Libra's typo-tolerant search work without MongoDB Atlas Search?**
    `SearchService` normalizes text (`Locale.ROOT` lowercase, punctuation removed), ranks `EXACT` > `PARTIAL` (prefix, substring, author, tag) > `FUZZY`, requiring all query tokens to match and applying Optimal String Alignment Damerau-Levenshtein distance thresholds (`0` for length 1–2, `1` for length 3–5, `2` for length >=6).
12. **How does `SearchService` match `"Jvaa"` to Java titles?**
    Standard Levenshtein assigns distance 2 to an adjacent transposition (`"va"` <-> `"av"`), which would exceed length-4 threshold 1. Implementing Optimal String Alignment (OSA) Damerau-Levenshtein treats an adjacent swap as distance 1, matching length-4 transposed queries cleanly.
13. **Why disable fuzzy matching on ISBNs?**
    An ISBN identifies an exact edition by checksum digit; a 1-digit typo refers to an unrelated book or invalid identifier, so matching another edition fuzzily would mislead librarians and students.
14. **Why apply category and availability filters before ranking and pagination?**
    Ranking or slicing first and filtering afterward breaks `totalItems`, `totalPages`, and page sizes (returning underfilled pages). Filtering Mongo/candidate lists before ranking preserves exact pagination invariants.
15. **How are overdue fines calculated cleanly without floating-point rounding bugs?**
    `FineCalculator` stores fines as integer `long` paise (`500` paise = `₹5`/day) using `ChronoUnit.DAYS.between(dueDate, referenceDate)` in a fixed injected `Clock` zoned to `Asia/Kolkata`.
16. **How is the assessed fine preserved once a loan is returned?**
    `Loan.markReturned` freezes `finalFinePaise` onto the persisted loan document so analytics and fine settlement never drift as future calendar days pass.
17. **What keeps `Book.availableCopies` consistent under concurrent checkouts/returns/cancellations?**
    `CirculationCoordinator` acquires a fair `ReentrantLock(true)` around `@Transactional` methods (`LoanTransactionService`, `ReservationTransactionService`), conditional `mongoTemplate.updateFirst` atomic predicates verify preconditions, a partial unique active-loan index blocks duplicates, and `verifyBookInvariant` asserts `availableCopies + activeLoans + readyHolds == totalCopies`.
18. **Why place `ReentrantLock` in `CirculationCoordinator` outside `@Transactional` rather than locking inside `@Transactional`?**
    Acquiring the lock inside an open transaction causes a second thread to start an earlier Mongo snapshot before acquiring the lock, triggering stale-read write conflicts; acquiring the lock *before* starting `@Transactional` avoids intra-JVM transaction collisions and avoids Spring proxy self-invocation issues.
19. **Why is `CirculationCoordinator` separate from `LoanTransactionService`?**
    Spring `@Transactional` proxies only intercept cross-bean calls; separating the lock coordinator prevents internal self-invocation from bypassing transaction boundaries.
20. **How does FIFO reservation allocation work?**
    Waiting reservations are ordered strictly by `(createdAt asc, id asc)`. When a copy is returned (or a `READY` hold expires/cancels), `ReservationAllocationSupport` promotes the oldest eligible active student (without an active loan on that title) to `READY` with a 48-hour pickup deadline (`readyUntil`) without restoring free `availableCopies`.
21. **How do expired `READY` reservations avoid permanently trapping stock?**
    Hold reconciliation (`CirculationCoordinator.reconcileExpiredReservationsIfAny()`) runs on demand before circulation mutations, reservation/loan/analytics/notification reads, and periodically every 5 minutes via `ReservationMaintenanceScheduler`, expiring elapsed holds (`!now.isBefore(readyUntil)`) and promoting the next FIFO waiter or returning stock.
22. **When is a loan eligible for renewal and what does renewal do?**
    A librarian calls `POST /api/loans/{id}/renew` on an `ACTIVE`, non-overdue loan with `renewalCount < 1` where no other student holds a `WAITING` or `READY` reservation (after expiring stale holds). `dueDate` extends by 7 days (`renewalCount` increments to `1`) without touching book stock.
23. **Why are notifications derived on the fly (`GET /api/notifications/me`) rather than stored in a `notifications` collection?**
    Storing notification documents risks stale alerts after a book is returned or renewed. Deriving mutually exclusive `overdue:` / `due:` and active `ready:` IDs directly from authoritative loan/reservation state ensures notifications are always accurate while React stores dismissal only for the browser session (`sessionStorage`).
24. **Why does Reading Insights display "completed loans" instead of "books read"?**
    Returning a borrowed copy proves circulation completion rather than verified reading completion; truthful product language avoids misleading claims.
25. **How does authentication work without JWTs?**
    Spring Security issues an `HttpOnly`, `SameSite=Lax` (`Secure` in `prod`) `JSESSIONID` session cookie on `POST /api/auth/login` (`BCryptPasswordEncoder` + `MongoUserDetailsService`), allowing instant server-side session invalidation on logout and zero token-storage XSS exposure in `localStorage`.
26. **How does CSRF protection work alongside the React SPA?**
    React fetches a per-session token from `GET /api/auth/csrf` (`Cache-Control: no-store`), holds it in memory, and sends `X-CSRF-TOKEN` via an Axios request interceptor on every `POST`, `PUT`, `PATCH`, and `DELETE`, refreshing the token after login/logout session rotation.
27. **How does `LoginRateLimiter` prevent DoS and permanent lockouts?**
    It uses two bounded synchronized `LinkedHashMap` LRU caches (`maxTrackedEntries = 4096`), keyed independently by `request.getRemoteAddr()` and normalized email (`Locale.ROOT`), expiring cleanly after `300` seconds via injected `Clock`, clearing the account bucket on successful login, and trusting `server.forward-headers-strategy=framework` in `prod` instead of raw client headers.
28. **Why does Spring Security return JSON `401`/`403` instead of redirecting to `/login`?**
    REST endpoints consumed by Axios cannot parse HTML redirect pages as JSON errors. Custom `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, and `GlobalExceptionHandler` return consistent `ErrorResponse` JSON (`code`, `message`, `fieldErrors`).
29. **Why use `HashRouter` (`/#/app/...`) in a single-JAR deployment?**
    All browser navigation remains client-side after the `#` fragment, so refreshing `/#/admin/analytics` requests `GET /` cleanly from Spring Boot while mistyped `/api/...` paths fall through cleanly to Spring Security (`401`) or `GlobalExceptionHandler` (`404` JSON) rather than serving HTML.
30. **Why did you enforce `<maven.compiler.release>21</maven.compiler.release>` even when running on JDK 26?**
    Setting the Java 21 release target guarantees compiled class files stay `major version: 65`, strictly compatible with Eclipse Temurin Java 21 JRE containers and grading environments, while quoting Surefire's Mockito `-javaagent` avoids Windows path-space startup issues and `jdk.tls.namedGroups` avoids JDK 26 post-quantum TLS alerts against Atlas proxies.
31. **What does the 7-day borrowing trend do on days with zero checkouts and why use `Asia/Kolkata`?**
    `AnalyticsService` builds 7 consecutive calendar dates ending on `FineCalculator.today()` (`Asia/Kolkata`) and defaults missing days to `0L`, avoiding UTC midnight skews and misleading sparse chart gaps.
32. **What happens if `DemoDataInitializer` or `DemoPasswordResetRunner` runs in production?**
    `application-prod.properties` defaults both `libra.seed.enabled=false` and `libra.demo-password-reset=false`, and `DemoPasswordResetRunner` carries `@Profile("!prod")`, ensuring production startups never overwrite data or reset account passwords.
