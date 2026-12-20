# Libra — Smart Library Management System

> **Live Website:** **[https://libra-11dt.onrender.com](https://libra-11dt.onrender.com)**  
> *(Hosted on Render's Free Tier — after 15 minutes of inactivity the service spins down, so an initial request may take ~30–60 seconds to wake.)*

**Libra** is a full-stack Smart Library Management System built as an Object-Oriented Programming in Java project. Every business rule, domain invariant, authentication check, atomic circulation workflow, overdue fine policy, explainable recommendation engine, typo-tolerant search matcher, and analytics aggregation runs authoritatively in **Java 21 / Spring Boot 4.1.3** backed by **MongoDB Atlas**. The **React 19 + Vite + Tailwind CSS v4** frontend is strictly a presentation layer that communicates exclusively with `/api` endpoints over session cookies and CSRF tokens.

---

## 1. Website Preview

Libra uses an editorial warm-paper (`#F7F6F2`), forest-green (`#263F35`), and muted-ochre (`#B68D57`) light palette paired with a neutral charcoal (`#121312` / `#171917`) dark mode, bundled `Inter` and `Lora` typography, accessible focus-trapped dialogs, and contextual guidance for first-time readers and librarians.

| Landing Page | Student Dashboard & Recommendations |
|---|---|
| ![Libra editorial landing page](docs/screenshots/01-landing-page.png) | ![Student workspace dashboard with KPIs and personalized recommendations](docs/screenshots/03-student-dashboard.png) |

| Typo-Tolerant Search (`"Pythn Programing"`) | Student Reservations Queue |
|---|---|
| ![Catalogue fuzzy search showing Similar match and shelf location](docs/screenshots/04-catalogue-fuzzy-search.png) | ![Student reservations page with active FIFO queue position](docs/screenshots/06-student-reservations.png) |

| Circulation Desk | Librarian Analytics |
|---|---|
| ![Librarian circulation table showing active checkouts, renew, and return actions](docs/screenshots/11-circulation-management.png) | ![Librarian analytics with 7-day trend and category demand charts](docs/screenshots/12-analytics-charts.png) |

| Dark Mode — Student Home | Dark Mode — Librarian Overview |
|---|---|
| ![Student dashboard in neutral charcoal dark mode](docs/screenshots/13-dark-student-dashboard.png) | ![Librarian dashboard and charts in neutral charcoal dark mode](docs/screenshots/15-dark-librarian-dashboard.png) |

> Browse the complete desktop, dark-mode, and mobile gallery in **[Visual Tour & Screenshots](docs/screenshots/README.md)**.

---

## 2. Key Features

- **Role-Separated Access Control**: Session-cookie + CSRF authentication (`BCryptPasswordEncoder`) separating `STUDENT` and `LIBRARIAN` capabilities, fortified with a bounded in-memory sliding-window login rate limiter (`429 RATE_LIMITED` + `Retry-After`) and clear email vs. student-code sign-in guidance.
- **Transactional Circulation Engine**: Atomic book issuing, 14-day due dates (`Asia/Kolkata`), 7-day single loan renewals, overdue fine computation (`₹5` / `500` paise per overdue day), frozen final fines on return, and desk fine settlement.
- **FIFO Smart Reservations & 48-Hour Holds**: Strict `(createdAt, id)` reservation queueing on unavailable titles, automatic return-to-reservation `READY` allocation, 48-hour expiration reconciliation (`ReservationMaintenanceScheduler` + on-demand checks), and strict inventory reconciliation (`totalCopies == availableCopies + activeLoans + readyReservationHolds`).
- **Live Catalogue Summary & Shelf Locator**: Authoritative collection availability totals (`GET /api/books/summary` excluding archived counts from non-librarians) and dedicated physical stack coordinates (`Floor · Rack · Shelf`) editable without altering stock counts.
- **Deterministic Explainable Recommendations**: Pure Java Strategy-pattern recommendation engine (`PersonalizedRecommendation` and `PopularBookRecommendation` cold-start fallback) returning transparent human-readable reason labels.
- **Typo-Tolerant Catalogue Search**: Optimal String Alignment (OSA) Damerau-Levenshtein matching handling missing letters and adjacent letter swaps across normalized multi-token queries while preserving exact ISBN lookups.
- **Server-Side Analytics, Notifications & Reading Insights**: Seven-day zero-filled borrowing activity, category popularity, top borrowed titles, derived overdue/due-soon/ready alerts (`GET /api/notifications/me`), and editable annual completed-loan goals.

---

## 3. Student & Librarian Capabilities

### Student Capabilities
- Sign in securely via session cookie + CSRF and inspect personal loan KPIs, active checkouts, due-soon warnings, and accrued fines.
- Receive up to 5 explainable book recommendations shaped by borrowing history and preferred subjects.
- Search the catalogue with typo tolerance, filter by subject or shelf availability, browse paginated results, and view exact physical stack coordinates (`Floor · Rack · Shelf`).
- Place and cancel FIFO reservations on unavailable titles, inspect live waiting queue positions or 48-hour `READY` collection windows, view derived notifications, and configure annual completed-loan goals (`1–100`).

### Librarian Capabilities
- Monitor collection utilization, active/overdue checkouts, held copies, settled vs. unsettled fines, 7-day checkouts, and category demand charts.
- Add titles, update metadata, adjust copy stock (blocked below currently allocated copies), and soft-archive unallocated titles.
- Create student accounts with unique normalized student codes and manage student profiles.
- Issue available or `READY`-held copies, renew eligible loans (`+7` days once), process atomic book returns, settle assessed fines, and monitor the reservation queue.

---

## 4. Technology Stack

| Layer | Technologies |
|---|---|
| **Backend Language & Framework** | Java (compilation target **Java 21**), Spring Boot `4.1.3`, Spring Web MVC, Spring Data MongoDB, Spring Security, Bean Validation |
| **Database** | MongoDB Atlas (`libra_db`), replica-set multi-document `@Transactional` support via `MongoTransactionManager` |
| **Frontend Presentation** | React `19.2`, Vite `8.4`, JavaScript (`.jsx`/`.js`), Tailwind CSS v4, `shadcn/ui`-pattern components, `react-router-dom` (`HashRouter`), Axios, `lucide-react`, `recharts` |
| **Build & Packaging** | Maven Wrapper (`mvnw` / `mvnw.cmd`), npm (`npm.cmd`), executable single-JAR embedding static React assets, multi-stage `Dockerfile` |
| **Testing** | JUnit 5, Mockito, Spring `@WebMvcTest` MockMvc, ESLint, live Atlas acceptance harness, Chrome DevTools Protocol headless verification |

---

## 5. System Architecture

```mermaid
flowchart LR
    Browser["React 19 SPA (HashRouter, Axios, Light/Dark UI)"]
    Security["Spring Security Filter Chain (CsrfFilter, LoginRateLimitFilter, HttpSession + BCrypt)"]
    Controllers["Thin REST Controllers (/api/** + Bean Validation + GlobalExceptionHandler)"]
    Coordinator["CirculationCoordinator (ReentrantLock(true) + Retry Guard)"]
    Services["Domain & Intelligent Services (@Transactional Loan/Reservation, Search, Recommendation, Analytics)"]
    Atlas["MongoDB Atlas (users, books, loans, reservations + Partial Unique Indexes)"]

    Browser -- "Same-Origin /api (Cookie + X-CSRF-TOKEN)" --> Security
    Security --> Controllers
    Controllers --> Coordinator
    Controllers --> Services
    Coordinator --> Services
    Services -- "Spring Data MongoDB / MongoTransactionManager" --> Atlas
```

- **Strict Layer Separation**: Controllers validate DTOs and never serialize `@Document` persistence entities, `passwordHash`, or internal stack traces ([`GlobalExceptionHandler.java`](backend/src/main/java/com/libra/exception/GlobalExceptionHandler.java)).
- **HashRouter + Single-Origin Packaging**: Client routes stay in `#/...` fragments so refreshing any view loads `/` from Spring Boot without conflicting with `/api/**` JSON error handling.

---

## 6. Object-Oriented Programming Implementation

Libra avoids Lombok and code-generation shortcuts so all constructors, defensive copies, access modifiers, and domain methods remain explicit and inspectable.

```mermaid
classDiagram
    class LibraryMember {
        <<abstract>>
        -String id
        -String name
        -String email
        -boolean active
        +getRole()* Role
        +canBorrow()* boolean
        +getMaxActiveLoans()* int
        +canManageInventory()* boolean
    }
    class Student {
        +int MAX_ACTIVE_LOANS
        +getRole() Role
        +canBorrow() boolean
        +getMaxActiveLoans() int
        +canManageInventory() boolean
        +canBorrowMore(int active) boolean
    }
    class Librarian {
        +getRole() Role
        +canBorrow() boolean
        +getMaxActiveLoans() int
        +canManageInventory() boolean
    }
    LibraryMember <|-- Student
    LibraryMember <|-- Librarian

    class Book {
        -ShelfLocation shelfLocation
        -int totalCopies
        -int availableCopies
        -boolean archived
        +adjustStock(int, int, Instant)
        +checkoutCopy(Instant)
        +checkinCopy(Instant)
        +archive(int, Instant)
    }
    class ShelfLocation {
        <<final>>
        -String floor
        -String rack
        -String shelf
        +formatCoordinates() String
    }
    Book *-- ShelfLocation

    class RecommendationStrategy {
        <<interface>>
        +recommend(RecommendationContext) List~Recommendation~
    }
    class PersonalizedRecommendation
    class PopularBookRecommendation
    RecommendationStrategy <|.. PersonalizedRecommendation
    RecommendationStrategy <|.. PopularBookRecommendation
```

### The Four Pillars in Working Java Code

#### 1. Encapsulation
Domain entities keep fields `private`, omit arbitrary setters, defensively copy collections (`List.copyOf` / `Map.copyOf`), and enforce invariants inside explicit domain methods:
- **Inventory & Stock Protection ([`Book.java`](backend/src/main/java/com/libra/model/Book.java#L136-L187))**: `adjustStock`, `checkoutCopy`, `checkinCopy`, and `archive` prevent negative stock, archived edits, and reducing stock below allocated copies.
- **Loan Lifecycle & Frozen Fines ([`Loan.java`](backend/src/main/java/com/libra/model/Loan.java#L105-L167))**: `markReturned`, `renew`, and `settleFine` ensure an active loan can only be returned once, renewed at most once when non-overdue, and settled only after positive fine assessment.
- **Reservation Transitions ([`Reservation.java`](backend/src/main/java/com/libra/model/Reservation.java#L66-L105))**: `markReady`, `markFulfilled`, `cancel`, and `expire` guard every valid lifecycle transition.
- **Immutable Coordinates ([`ShelfLocation.java`](backend/src/main/java/com/libra/model/ShelfLocation.java#L8-L44))** and **User Normalization ([`User.java`](backend/src/main/java/com/libra/model/User.java#L112-L151))**: Normalize email, ISBN, HTTPS cover URLs, tags, and validate `[1..100]` annual reading goals inside the domain model.

```java
// backend/src/main/java/com/libra/model/Book.java
public void adjustStock(int newTotalCopies, int allocatedCopies, Instant now) {
    if (this.archived) {
        throw new ConflictException("BOOK_ARCHIVED", "Cannot adjust stock for an archived book.");
    }
    if (newTotalCopies < 0 || newTotalCopies > MAX_TOTAL_COPIES) {
        throw new ValidationException(
                "Total copies must be between 0 and " + MAX_TOTAL_COPIES + ".");
    }
    if (allocatedCopies < 0 || newTotalCopies < allocatedCopies) {
        throw new ConflictException(
                "STOCK_CONFLICT",
                "Total copies (" + newTotalCopies + ") cannot be less than allocated copies (" + allocatedCopies + ").");
    }
    this.totalCopies = newTotalCopies;
    this.availableCopies = newTotalCopies - allocatedCopies;
    this.updatedAt = now;
}
```

#### 2. Abstraction
Common member contracts, recommendation algorithms, and health checks are modeled via abstract base classes and Java interfaces rather than hardwired conditional branching:
- **`LibraryMember` ([`LibraryMember.java`](backend/src/main/java/com/libra/model/LibraryMember.java))**: Declares abstract role capability contracts `getRole()`, `canBorrow()`, `getMaxActiveLoans()`, and `canManageInventory()` while sharing immutable member identity fields and defensive `List.copyOf(preferredCategories)`.
- **`RecommendationStrategy` ([`RecommendationStrategy.java`](backend/src/main/java/com/libra/recommendation/RecommendationStrategy.java))**: Abstracts recommendation scoring behind `recommend(RecommendationContext)`.
- **`DatabaseHealthProbe` ([`DatabaseHealthProbe.java`](backend/src/main/java/com/libra/service/DatabaseHealthProbe.java))**: Abstracts MongoDB liveness probing for clean unit testing and decoupling from `HealthController`.

#### 3. Inheritance
`User` persists member records cleanly in MongoDB and maps each account via [`toDomainMember()`](backend/src/main/java/com/libra/model/User.java#L112-L118) into specialized `final` domain subclasses that extend `LibraryMember` (single-class inheritance in Java):
- **`Student` ([`Student.java`](backend/src/main/java/com/libra/model/Student.java))**: Extends `LibraryMember`, sets `MAX_ACTIVE_LOANS = 3`, permits borrowing when `isActive()`, denies inventory management, and provides `canBorrowMore(int currentActiveLoans)`.
- **`Librarian` ([`Librarian.java`](backend/src/main/java/com/libra/model/Librarian.java))**: Extends `LibraryMember`, returns `0` max loans (`canBorrow() == false`), and permits inventory management when `isActive()`.
- **Custom Exception Hierarchy ([`LibraException.java`](backend/src/main/java/com/libra/exception/LibraException.java))**: Abstract runtime exception base extended by `ConflictException`, `ValidationException`, `ForbiddenException`, `ResourceNotFoundException`, and `DatabaseUnavailableException`.

```java
// backend/src/main/java/com/libra/model/User.java
public LibraryMember toDomainMember() {
    return switch (role) {
        case STUDENT -> new Student(
                id, name, email, active, department, studentCode, preferredCategories);
        case LIBRARIAN -> new Librarian(id, name, email, active, department);
    };
}
```

#### 4. Polymorphism
- **Runtime Strategy Dispatch ([`RecommendationService.java`](backend/src/main/java/com/libra/service/RecommendationService.java))**: Invokes `RecommendationStrategy.recommend(RecommendationContext)` polymorphically across [`PersonalizedRecommendation`](backend/src/main/java/com/libra/recommendation/PersonalizedRecommendation.java) and [`PopularBookRecommendation`](backend/src/main/java/com/libra/recommendation/PopularBookRecommendation.java) depending on whether the student has borrowing history or preferred categories.
- **Subtype Behavior Overriding**: Services inspect `LibraryMember` capabilities (`canBorrow()`, `getMaxActiveLoans()`, `canManageInventory()`) and `Student`/`Librarian` polymorphic overrides rather than raw string role flags.
- **Method & Constructor Overloading**: [`SearchService`](backend/src/main/java/com/libra/search/SearchService.java#L29-L40) overloads `search(candidates, rawQuery)` and `search(candidates, rawQuery, limit)`; [`RecommendationService`](backend/src/main/java/com/libra/service/RecommendationService.java#L46-L52) overloads `recommendForStudent(studentId)` and `recommendForStudent(studentId, limit)`; [`LibraException`](backend/src/main/java/com/libra/exception/LibraException.java#L15-L25) overloads 3-argument and 4-argument constructors.

### Additional Java Concepts Used in Source

| Concept | Implementing Class / Method | Practical Purpose in Libra | Source Link |
|---|---|---|---|
| **Classes & Objects** | `Book`, `Loan`, `Reservation`, `User` | Models core library entities with rich domain invariants | [`Book.java`](backend/src/main/java/com/libra/model/Book.java) |
| **Constructors & Overloading** | Domain `protected` + parameterized constructors; `LibraException` | Supports Spring Data persistence hydration while guarding object creation invariants | [`LibraException.java`](backend/src/main/java/com/libra/exception/LibraException.java) |
| **Access Modifiers** | `private` fields, `protected` JPA/Mongo no-arg constructors, `public` domain APIs | Enforces boundary encapsulation and prevents external mutation of copy counts or fine state | [`Loan.java`](backend/src/main/java/com/libra/model/Loan.java) |
| **Composition (*has-a*)** | `Book` embeds immutable `final class ShelfLocation` | Models physical stack coordinates (`floor`, `rack`, `shelf`) cleanly without inheritance | [`ShelfLocation.java`](backend/src/main/java/com/libra/model/ShelfLocation.java) |
| **Interfaces** | `RecommendationStrategy`, `DatabaseHealthProbe`, `*Repository` | Decouples recommendation algorithms, health checks, and Mongo persistence from callers | [`RecommendationStrategy.java`](backend/src/main/java/com/libra/recommendation/RecommendationStrategy.java) |
| **Packages** | `com.libra.{config,controller,dto,exception,model,recommendation,repository,search,security,seed,service}` | Organizes domain, web, security, and algorithmic concerns cleanly | [`LibraApplication.java`](backend/src/main/java/com/libra/LibraApplication.java) |
| **Enums** | `Role`, `LoanStatus`, `ReservationStatus`, `NotificationType`, `SearchMatchType` | Guarantees type-safe domain states (e.g., `ReservationStatus.isActive()`) | [`ReservationStatus.java`](backend/src/main/java/com/libra/model/ReservationStatus.java) |
| **Collections & Generics** | `List<T>`, `Set<T>`, `LinkedHashMap` LRU cache, `PageResponse<T>` | Handles batch lookups without N+1 queries, unique normalized tags, and rate-limit LRU eviction | [`LoginRateLimiter.java`](backend/src/main/java/com/libra/security/LoginRateLimiter.java) |
| **Exception Handling** | `@RestControllerAdvice` mapping `LibraException` subclasses | Translates domain conflicts (`409`), validation errors (`400`), and DB outages (`503`) to safe JSON | [`GlobalExceptionHandler.java`](backend/src/main/java/com/libra/exception/GlobalExceptionHandler.java) |
| **Thread Synchronization** | `CirculationCoordinator` (`ReentrantLock(true)` + `try/finally`) | Serializes concurrent loan, reservation, and stock writes inside the JVM before Mongo transactions open | [`CirculationCoordinator.java`](backend/src/main/java/com/libra/service/CirculationCoordinator.java) |
| **Database Transactions** | `@Transactional` in `LoanTransactionService` & `ReservationTransactionService` | Ensures multi-document inventory + loan + reservation updates commit atomically or roll back in Atlas | [`LoanTransactionService.java`](backend/src/main/java/com/libra/service/LoanTransactionService.java) |
| **String Handling** | `SearchService` normalization/tokenization + OSA matrix; ISBN/email normalization | Standardizes identifiers and ranks exact, partial, and fuzzy typo matches in Java | [`SearchService.java`](backend/src/main/java/com/libra/search/SearchService.java) |

---

## 7. Academic Java Syllabus Alignment (UNIT I – UNIT V)

| Syllabus Unit | Covered Syllabus Concepts | Actual Libra Implementation |
|---|---|---|
| **UNIT I — Introduction** | Real-world OOP modeling benefits, modularity, data protection, maintainability | Separates library domain rules (`model`, `service`, `recommendation`, `search`) from thin Spring controllers and React presentation, replacing error-prone raw map/script logic with self-validating objects |
| **UNIT II — Java Basics** | Classes, objects, constructors, access control (`private`/`protected`/`public`), `this`, method & constructor overloading, enums, numeric/date arithmetic | `Book`, `Loan`, `Reservation`, `User`, `ShelfLocation`, `FineCalculator` (`long` paise math avoiding floating-point error), `SearchService.search(...)` / `LibraException(...)` overloading, `LoanStatus` & `ReservationStatus` enums |
| **UNIT III — Inheritance, Packages & Interfaces** | Abstract classes, single-class inheritance, interfaces, polymorphism, composition, packages, `java.util` collections | `LibraryMember` -> `Student` & `Librarian`; `RecommendationStrategy` -> `PersonalizedRecommendation` & `PopularBookRecommendation`; `Book` *-- `ShelfLocation`; `com.libra.*` packages; `List`, `Map`, `Set`, `LinkedHashMap`, `Comparator` |
| **UNIT IV — Exception Handling & Multithreading** | `try/catch/finally`, `throw`, custom exception hierarchy, concurrency & synchronization | Custom `LibraException` subclasses (`ConflictException`, `ValidationException`, `ForbiddenException`, `ResourceNotFoundException`) handled globally; `CirculationCoordinator` uses fair `ReentrantLock(true)` with `try/finally` unlock around `@Transactional` multi-document operations (`MongoTransactionManager`). *(Scope note: JVM lock synchronization coordinates web/scheduler request threads while Spring/MongoDB transactions enforce multi-document ACID rollback — manual `Thread` subclassing, `ThreadGroup`, or daemon-thread management are not fabricated.)* |
| **UNIT V — Strings** | String normalization, trimming, case-folding (`Locale.ROOT`), regex tokenization, character access (`charAt`) | `SearchService.normalizeText` & `damerauLevenshtein` inspect characters via `source.charAt(i - 1)` / `target.charAt(j - 2)` to score adjacent transpositions; `Book.normalizeOptionalIsbn` and `User.normalizeEmail` sanitize user inputs |

> Detailed OOP proofs and UML diagrams are available in **[`docs/OOP.md`](docs/OOP.md)** and **[`docs/UML.md`](docs/UML.md)**.

---

## 8. Intelligent Algorithms & Business Rules (Java-Only)

All intelligent behavior runs deterministically in Java (`com.libra.*`) without external AI APIs or trained ML models:

- **Recommendation Scoring ([`PersonalizedRecommendation.java`](backend/src/main/java/com/libra/recommendation/PersonalizedRecommendation.java))**: Excludes archived, `availableCopies == 0`, and previously borrowed titles; assigns deterministic capped signals per title (`+5` top borrowed subject or saved preference, `+3` top author, `+2` matching normalized tag, `+1` top-10 popular book with `>=1` loan), attaches human-readable reasons, and falls back to [`PopularBookRecommendation`](backend/src/main/java/com/libra/recommendation/PopularBookRecommendation.java) on cold start.
- **Typo-Tolerant Search ([`SearchService.java`](backend/src/main/java/com/libra/search/SearchService.java))**: Applies category/availability filters first, ranks `EXACT` > `PARTIAL` (title prefix/substring, author, tag) > `FUZZY` (requiring all query tokens to match via Optimal String Alignment Damerau-Levenshtein with length-aware thresholds: `0` edits for length `<=2`, `1` edit for `3–5`, `2` edits for `>=6`, treating adjacent character swaps such as `"Jvaa"` -> `"Java"` as cost `1`), and intentionally disables fuzzy matching on ISBN identifiers.
- **Analytics ([`AnalyticsService.java`](backend/src/main/java/com/libra/service/AnalyticsService.java))**: Computes active titles, `availableCopies`, `heldCopies` (`READY` holds), `borrowedCopies`, overdue/due-soon counts, settled vs. unsettled fines, 7-day zero-filled checkout trends (`Asia/Kolkata`), category popularity, and top 5 titles directly from MongoDB collections.
- **Circulation, Renewals, Fines & Reservations ([`FineCalculator.java`](backend/src/main/java/com/libra/service/FineCalculator.java), [`LoanTransactionService.java`](backend/src/main/java/com/libra/service/LoanTransactionService.java), [`ReservationAllocationSupport.java`](backend/src/main/java/com/libra/service/ReservationAllocationSupport.java))**:
  - 14-day default loan duration (`MAX_ACTIVE_LOANS = 3`), **₹5/day (`500` paise)** overdue accrual in `Asia/Kolkata`, frozen on return (`finalFinePaise`).
  - Maximum 1 renewal (`+7` days from existing due date), rejected when overdue or when another student holds an active reservation.
  - FIFO `(createdAt, id)` reservation queue; `READY` holds grant a 48-hour collection window reconciled both on-demand and on a 5-minute schedule (`ReservationMaintenanceScheduler`), always preserving `totalCopies == availableCopies + activeLoans + readyReservationHolds`.

---

## 9. Project Directory Structure

```text
Libra/
├── .dockerignore
├── .env.example
├── .gitignore
├── DESIGN.md
├── Dockerfile
├── README.md
├── backend/
│   ├── mvnw / mvnw.cmd / .mvn/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/libra/
│       │   │   ├── LibraApplication.java
│       │   │   ├── config/          # ClockConfig, MongoConfig, MongoIndexInitializer, SchedulingConfig
│       │   │   ├── controller/      # 11 thin REST controllers (/api/**)
│       │   │   ├── dto/             # 26 validated request/response Java records & DTOs
│       │   │   ├── exception/       # LibraException hierarchy & GlobalExceptionHandler
│       │   │   ├── model/           # LibraryMember, Student, Librarian, Book, ShelfLocation, Loan, Reservation, User, Enums
│       │   │   ├── recommendation/  # RecommendationStrategy, PersonalizedRecommendation, PopularBookRecommendation
│       │   │   ├── repository/      # Spring Data MongoDB repositories
│       │   │   ├── search/          # SearchService (OSA Damerau-Levenshtein), SearchMatch, SearchMatchType
│       │   │   ├── security/        # SecurityConfig, LoginRateLimiter/Filter, CSRF/JSON error handlers, PasswordPolicy
│       │   │   ├── seed/            # Idempotent DemoDataInitializer & local DemoPasswordResetRunner
│       │   │   └── service/         # CirculationCoordinator, Loan/Reservation transaction & query services, Analytics, Fines
│       │   └── resources/
│       │       ├── application.properties
│       │       └── application-prod.properties
│       └── test/java/com/libra/     # 28 JUnit 5 & Spring @WebMvcTest test suites (75 tests)
├── docs/
│   ├── screenshots/                 # 12 curated UI screenshots + visual tour README
│   ├── API.md
│   ├── ARCHITECTURE.md
│   ├── DECISIONS.md
│   ├── DEMO.md
│   ├── DEPLOYMENT.md
│   ├── OOP.md
│   ├── TESTING.md
│   ├── UML.md
│   └── VIVA_GUIDE.md
└── frontend/
    ├── package.json / package-lock.json
    ├── vite.config.js               # Dev proxy (/api -> http://localhost:8080) & @ alias
    └── src/
        ├── api/client.js            # Axios withCredentials + CSRF header injection
        ├── components/              # AppShell, BookCard, BookCover, AnalyticsCharts, ThemeToggle, ui/*
        ├── context/                 # AuthContext, ThemeContext, ToastContext
        ├── pages/                   # Public, Student Workspace, and Librarian Operations pages
        └── App.jsx                  # HashRouter routes & role-protected guards
```

---

## 10. Installation Prerequisites & Environment Configuration

- **Java**: JDK 21+ (compilation targets Java 21 via `<maven.compiler.release>21</maven.compiler.release>`)
- **Node.js & npm**: Node.js 22 LTS+ and npm (`npm.cmd` on Windows PowerShell)
- **Database**: MongoDB Atlas replica-set cluster (`LibraCluster`, database `libra_db`, scoped `readWrite` database user)
- **Maven**: Bundled via Maven Wrapper (`./mvnw` / `.\mvnw.cmd` — no global Maven required)

### Secure Environment Setup

Copy [`.env.example`](.env.example) for reference and supply secrets **exclusively via terminal environment variables** (never commit `.env`, passwords, or authenticated URIs):

| Variable | Default / Required | Purpose |
|---|---|---|
| `MONGODB_URI` | Required for live DB | Authenticated `mongodb+srv://...` connection string targeting `libra_db` |
| `PORT` | `8080` | HTTP server port |
| `SPRING_PROFILES_ACTIVE` | `default` | Use `prod` only behind HTTPS proxy termination (`Secure` session cookies) |
| `LIBRA_SEED_ENABLED` | `false` | Enables idempotent `DemoDataInitializer` on empty databases when `true` |
| `LIBRA_LIBRARIAN_PASSWORD` | Required when seeding/resetting | Private initial password (`10–72` UTF-8 bytes) for `librarian@example.test` |
| `LIBRA_STUDENT_PASSWORD` | Required when seeding/resetting | Private initial password (`10–72` UTF-8 bytes) for `student@example.test` |
| `LIBRA_DEMO_PASSWORD_RESET` | `false` | Enables local-only `@Profile("!prod")` `DemoPasswordResetRunner` when `true` |

---

## 11. Local Development & Demo Walkthrough

### Running Backend & Frontend Locally

```powershell
# Terminal 1 — Spring Boot API on :8080 (Windows JDK 26 example targeting Java 21 bytecode)
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-26.0.2'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$env:MONGODB_URI = '<YOUR_ATLAS_SRV_URI>'
Set-Location backend
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.jvmArguments=-Djdk.tls.namedGroups=x25519,secp256r1,secp384r1'
```

```powershell
# Terminal 2 — React + Vite on :5173 (proxies /api -> :8080)
Set-Location frontend
npm.cmd ci
npm.cmd run dev
```

Open `http://localhost:5173` in a browser and confirm `/api/health` and `/api/health/db` report healthy status.

### Two-Session Student & Librarian Walkthrough

Use two separate browser profiles or sessions (passwords must be configured locally via `LIBRA_SEED_ENABLED=true` or `DemoPasswordResetRunner`, never stored in code):

1. **Authentication vs. Authorization**: Signing in (`POST /api/auth/login`) authenticates the user via `HttpOnly` `JSESSIONID` cookie and rotates CSRF (`GET /api/auth/csrf`), while Spring Security request matchers + method/service checks authorize each endpoint strictly by role (`STUDENT` vs. `LIBRARIAN`) and ownership (`studentId`).
2. **Librarian Desk (`librarian@example.test`)**: Create student accounts in `/#/admin/students`, add or update titles in `/#/admin/books`, issue an available book to `student@example.test` in `/#/admin/loans`, extend a checkout once (`Renew`, `+7` days), return an overdue book to assess `₹5/day` fines, settle the fine, and monitor `/#/admin/analytics`.
3. **Student Workspace (`student@example.test`)**: Inspect personalized recommendations in `/#/app/dashboard`, run typo searches (`"Pythn Programing"`, `"Jvaa"`) in `/#/app/books`, view stack coordinates in `/#/app/books/:id`, reserve an unavailable book (`0` free copies) and verify automatic `WAITING -> READY` promotion when the librarian returns a copy, inspect `/#/app/notifications`, and update your annual completed-loan goal in `/#/app/insights`.

See **[`docs/DEMO.md`](docs/DEMO.md)** for the full step-by-step evaluation walkthrough.

---

## 12. Testing & Verification Summary

| Suite / Check | Scope & Condition | Observed Result |
|---|---|---|
| **Java Regression Suite & Maven Package** | `.\mvnw.cmd -o "-Daether.syncContext.named.factory=noop" clean package` across 28 JUnit/Mockito/`@WebMvcTest` suites (compiled `--release 21` on local JDK `26.0.2`, including `/api/books/summary` tests) | **PASS — 77/77 tests** (`0` failures, `0` errors, `0` skipped) |
| **Frontend Lint & Production Build** | `npm.cmd run lint` and `npm.cmd run build` | **PASS** — `0` ESLint errors/warnings; `2953` modules bundled |
| **Live Atlas Concurrency & Transactions (`libra_test`)** | Isolated `Stage2AtlasAcceptance` harness against real Atlas replica set | **PASS — 28/28 checks** (tx rollback, concurrent final copy & slot races, duplicate reservations, partial unique indexes, FIFO allocation, 48h expiry & scheduler cleanup, pickup fulfillment, renewals, `3000`-paise fine settlement persistence, zero inventory drift) |
| **Live API & Security (`libra_db` & `libra_test`)** | Live Spring Boot + Atlas verification | **PASS** — health/DB probes, CSRF, `401`/`403`/`404` JSON errors, `429 RATE_LIMITED` + expiry recovery, zero `passwordHash` leakage, `/api/books/summary` role-filtered counts, fuzzy search, recommendations, analytics reconciliation |
| **Browser Responsive & Theme Verification** | Headless Chrome CDP (`1440×900` desktop & `375×812` mobile, light & neutral-charcoal dark modes) across student/librarian workflows | **PASS** — 17 verified screenshots, zero console errors, zero JS exceptions, zero horizontal overflow |
| **Single-JAR Production Packaging (`default` & `prod`)** | React assets embedded in `BOOT-INF/classes/static/`; executed on `:8080` & `:18090` (`X-Forwarded-Proto: https`) | **PASS** — static assets, `/favicon.svg`, `/api/**`, HashRouter refresh, and `prod` `Secure; HttpOnly; SameSite=Lax` cookies verified |
| **Cloud Docker Build, Java 21 Runtime & Hosted HTTPS** | Render Free Web Service (Singapore) running `eclipse-temurin:21-jre` (Java `21.0.13.1`), `prod` profile behind HTTPS proxy | **PASS** — 75/75 backend tests passed during Docker build; `/api/health`, `/api/health/db`, `Secure; HttpOnly; SameSite=Lax` cookies, CSRF, desktop/mobile UI, and `401`/`403` guards verified at [https://libra-11dt.onrender.com](https://libra-11dt.onrender.com) |

See **[`docs/TESTING.md`](docs/TESTING.md)** for complete test details.

---

## 13. Single-JAR Packaging & Optional Docker Deployment

```powershell
# 1. Build React assets and copy into backend static resources
Set-Location frontend
npm.cmd ci
npm.cmd run build

Set-Location ..\backend
$staticDir = 'src\main\resources\static'
if (Test-Path $staticDir) { Remove-Item -Recurse -Force $staticDir }
New-Item -ItemType Directory -Path $staticDir -Force | Out-Null
Copy-Item -Path ..\frontend\dist\* -Destination $staticDir -Recurse -Force

# 2. Package executable single JAR (bytecode targets Java 21)
.\mvnw.cmd -o "-Daether.syncContext.named.factory=noop" clean package
```

[`Dockerfile`](Dockerfile) and [`.dockerignore`](.dockerignore) provide an optional 3-stage container build (`node:22-alpine`, `eclipse-temurin:21-jdk`, non-root `eclipse-temurin:21-jre`). Before public deployment, restrict MongoDB Atlas Network Access to authorized hosting outbound IPs (never leave temporary development `0.0.0.0/0` rules open). See **[`docs/DEPLOYMENT.md`](docs/DEPLOYMENT.md)**.

### Automated CI/CD & Rollback Workflow

- **Pull Requests & `main` CI ([`.github/workflows/ci.yml`](.github/workflows/ci.yml))**: Runs `npm ci`, ESLint, `tests/dialog-focus-regression.mjs --dev` (React `StrictMode`), `npm run build`, `tests/dialog-focus-regression.mjs` (production bundle), and `./mvnw -B clean package` (77 Java tests + embedded static assets).
- **Protected Merge & Deployment**: Target `main` via pull requests with required `CI` checks (`Frontend Lint, Build & Dialog Regression` and `Backend Tests & Single-JAR Packaging`), optional GitHub Auto-Merge, and Render **Auto-Deploy: After CI Checks Pass**.
- **Post-Deploy Verification ([`.github/workflows/post-deploy-verify.yml`](.github/workflows/post-deploy-verify.yml))**: Runs after `CI` succeeds on `main`, verifies the new Render deploy commit (when `RENDER_API_KEY` and `RENDER_SERVICE_ID` GitHub secrets are set) and the newly built Vite entry asset on `https://libra-11dt.onrender.com/`, checks `/api/health` and `/api/health/db`, and runs a headless Chrome smoke test.
- **Safe Rollback**: Use Render **Rollback to Previous Deploy** and `git revert <commit>` on `main` without rewriting history or modifying production database records.

---

## 14. Additional Documentation

- **[`docs/OOP.md`](docs/OOP.md)** — Detailed Java OOP pillars, defensive patterns, and code proof
- **[`docs/UML.md`](docs/UML.md)** — Class, use-case, sequence, reservation state, and deployment Mermaid diagrams
- **[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)** — Layered design, MongoDB collections/indexes, and transaction locking model
- **[`docs/API.md`](docs/API.md)** — Complete REST API contracts, DTO payloads, and error codes
- **[`docs/DEMO.md`](docs/DEMO.md)** — Student and librarian live walkthrough guide
- **[`docs/TESTING.md`](docs/TESTING.md)** — Unit, MockMvc, live Atlas concurrency, browser, and single-JAR test reports
- **[`docs/VIVA_GUIDE.md`](docs/VIVA_GUIDE.md)** — 5-minute demo script and 32 academic viva questions & answers
- **[`docs/DEPLOYMENT.md`](docs/DEPLOYMENT.md)** — Single-JAR, Docker, MongoDB Atlas security, and Render hosting checklist
- **[`docs/DECISIONS.md`](docs/DECISIONS.md)** — Architectural decision record
- **[`DESIGN.md`](DESIGN.md)** — Editorial visual design tokens and component standards

---

## 15. Known Limitations

- Single-JVM `ReentrantLock` serialization (`CirculationCoordinator`) and in-memory `HttpSession` / `LoginRateLimiter` maps assume a single backend container instance; multi-instance horizontal scaling would require distributed locks, sessions, and rate counters (e.g., Redis).
- **Free-Tier Hosting Cold Starts**: On Render's Free Web Service (`512 MB` RAM, shared CPU), the container spins down after 15 minutes of inactivity. The next request incurs a ~30–60 second cold start, clears in-memory sessions and login rate-limit windows, and pauses background `@Scheduled` hold-expiry sweeps while asleep (on-demand hold expiration still reconciles active reservations when traffic resumes).
- Reading Insights records returned library loans (`completedThisYear`) rather than self-reported page-level reading progress.
- Notifications are derived dynamically inside the web workspace (`GET /api/notifications/me`) without external email, SMS, or push delivery.
- Book reservation fulfillment occurs physically via librarian checkout at the desk, after which `READY` holds transition to `FULFILLED` or expire automatically after 48 hours.

---

## 16. Contributors

- **Sushovan Baksi** ([@Optimus-9](https://github.com/Optimus-9)) — Architecture, core foundation, authentication, catalogue & circulation engine, live MongoDB Atlas recovery, verification integration, and repository finalization
- **Siddharth** ([@Siddharth65-lky](https://github.com/Siddharth65-lky)) — Intelligent recommendations, typo search, analytics, reservations, renewals, notifications, reading insights, UI polish, and academic documentation
- **Suraj Sinha** — UI/UX design, interface layout, usability improvements, visual consistency, and user experience refinement
