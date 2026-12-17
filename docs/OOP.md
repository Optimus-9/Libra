# Libra — Object-Oriented Design in Java

This document demonstrates how every object-oriented programming (OOP) concept in Libra is realized in working Java 21 code without Lombok, bytecode generation, or hidden boilerplate. All domain constructors, defensive copies, validation invariants, and strategy algorithms are explicit and inspectable.

---

## 1. Class Architecture Overview

```mermaid
classDiagram
  class LibraryMember {
    <<abstract>>
    -String id
    -String name
    -String email
    -boolean active
    -String department
    -String studentCode
    -List~String~ preferredCategories
    +getRole() Role*
    +canBorrow() boolean*
    +getMaxActiveLoans() int*
    +canManageInventory() boolean*
  }
  class Student {
    +int MAX_ACTIVE_LOANS
    +getRole() Role
    +canBorrow() boolean
    +getMaxActiveLoans() int
    +canManageInventory() boolean
    +canBorrowMore(int currentActiveLoans) boolean
  }
  class Librarian {
    +getRole() Role
    +canBorrow() boolean
    +getMaxActiveLoans() int
    +canManageInventory() boolean
  }
  LibraryMember <|-- Student
  LibraryMember <|-- Librarian

  class User {
    +toDomainMember() LibraryMember
  }
  User ..> LibraryMember : instantiates

  class RecommendationStrategy {
    <<interface>>
    +recommend(RecommendationContext context) List~Recommendation~
  }
  class PersonalizedRecommendation {
    +recommend(RecommendationContext context) List~Recommendation~
  }
  class PopularBookRecommendation {
    +recommend(RecommendationContext context) List~Recommendation~
  }
  RecommendationStrategy <|.. PersonalizedRecommendation
  RecommendationStrategy <|.. PopularBookRecommendation
  RecommendationService --> RecommendationStrategy : delegates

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
    -String floor
    -String rack
    -String shelf
    +formatCoordinates() String
  }
  Book *-- ShelfLocation : composes

  class Loan {
    -LoanStatus status
    -int renewalCount
    -long finalFinePaise
    -boolean fineSettled
    +markReturned(LocalDate, long, String)
    +renew(LocalDate) LocalDate
    +settleFine(String, Instant)
  }
  class Reservation {
    -ReservationStatus status
    -Instant readyUntil
    +markReady(Instant, Instant)
    +markFulfilled(Instant)
    +cancel(Instant)
    +expire(Instant)
  }

  class DatabaseHealthProbe {
    <<interface>>
    +checkDatabaseHealth() DatabaseHealthResult
  }
  DatabaseHealthProbe <|.. MongoDatabaseHealthProbe
```

---

## 2. The Four Pillars of OOP in Working Code

### Pillar 1: Encapsulation & Domain Invariants

Domain entities (`Book`, `Loan`, `Reservation`, `User`, `ShelfLocation`) keep fields `private`, omit arbitrary public setters, copy mutable collections defensively, and permit state changes exclusively through named domain behavior methods that enforce invariants before mutating state.

**Real Code Excerpt — [`Book.java`](../backend/src/main/java/com/libra/model/Book.java#L140-L187):**
```java
public void adjustStock(int newTotalCopies, int allocatedCopies, Instant now) {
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

public void checkoutCopy(Instant now) {
    if (this.archived) {
        throw new ConflictException("BOOK_ARCHIVED", "Archived books cannot be issued.");
    }
    if (this.availableCopies <= 0) {
        throw new ConflictException(
                "BOOK_UNAVAILABLE", "No unallocated copies are available for this title.");
    }
    this.availableCopies -= 1;
    this.updatedAt = now;
}
```

**Real Code Excerpt — [`Loan.java`](../backend/src/main/java/com/libra/model/Loan.java#L105-L162):**
- `markReturned(LocalDate, long, String)` rejects non-active loans (`LOAN_ALREADY_RETURNED`), negative fines, and return dates earlier than `issueDate`, and atomically initializes `fineSettled = (assessedFinePaise == 0L)`.
- `renew(LocalDate)` rejects returned loans, renewals exceeding `MAX_RENEWALS = 1`, and overdue loans (`LOAN_OVERDUE`), extending `dueDate` by `RENEWAL_DAYS = 7`.
- `Book.getTags()` and `LibraryMember.getPreferredCategories()` return immutable defensive copies (`List.copyOf(...)` / `Collections.unmodifiableList(...)`) so external callers cannot bypass domain rules.

### Pillar 2: Abstraction

Contracts decouple callers from specific implementations:
1. **`LibraryMember`** ([`LibraryMember.java`](../backend/src/main/java/com/libra/model/LibraryMember.java)) declares abstract role capabilities (`getRole()`, `canBorrow()`, `getMaxActiveLoans()`, `canManageInventory()`) without exposing Mongo persistence concerns.
2. **`RecommendationStrategy`** ([`RecommendationStrategy.java`](../backend/src/main/java/com/libra/recommendation/RecommendationStrategy.java)) defines one pure contract (`List<Recommendation> recommend(RecommendationContext context)`).
3. **`DatabaseHealthProbe`** ([`DatabaseHealthProbe.java`](../backend/src/main/java/com/libra/service/DatabaseHealthProbe.java)) abstracts Mongo connectivity probing cleanly from `HealthController` so controller slice tests mock the interface rather than database drivers.
4. **Spring Data Repositories** (`UserRepository`, `BookRepository`, `LoanRepository`, `ReservationRepository`) extend `MongoRepository<T, String>` behind clear interface boundaries.

### Pillar 3: Inheritance

MongoDB stores a flat `users` document (`User`) with a `Role` enum (`STUDENT` / `LIBRARIAN`) to avoid brittle polymorphic serialization issues, while `User.toDomainMember()` instantiates the proper `LibraryMember` subclass (`Student` or `Librarian`) whenever business logic checks permissions or eligibility.

**Real Code Excerpt — [`LibraryMember.java`](../backend/src/main/java/com/libra/model/LibraryMember.java#L10-L43), [`Student.java`](../backend/src/main/java/com/libra/model/Student.java#L8-L45), [`Librarian.java`](../backend/src/main/java/com/libra/model/Librarian.java#L8-L32):**
```java
public abstract class LibraryMember {
    public abstract Role getRole();
    public abstract boolean canBorrow();
    public abstract int getMaxActiveLoans();
    public abstract boolean canManageInventory();
}

public final class Student extends LibraryMember {
    public static final int MAX_ACTIVE_LOANS = 3;

    @Override public Role getRole() { return Role.STUDENT; }
    @Override public boolean canBorrow() { return isActive(); }
    @Override public int getMaxActiveLoans() { return MAX_ACTIVE_LOANS; }
    @Override public boolean canManageInventory() { return false; }

    public boolean canBorrowMore(int currentActiveLoans) {
        return canBorrow() && currentActiveLoans >= 0 && currentActiveLoans < MAX_ACTIVE_LOANS;
    }
}

public final class Librarian extends LibraryMember {
    @Override public Role getRole() { return Role.LIBRARIAN; }
    @Override public boolean canBorrow() { return false; }
    @Override public int getMaxActiveLoans() { return 0; }
    @Override public boolean canManageInventory() { return isActive(); }
}
```

In `LoanTransactionService` (`issueBook`, `requireActiveLibrarian`) and `ReservationTransactionService` (`createReservation`), calling `LibraryMember member = user.toDomainMember()` allows the service to evaluate `canBorrow()` / `canManageInventory()` polymorphically without duplicating role logic.

### Pillar 4: Polymorphism & Method Overloading

1. **Runtime Polymorphism (Strategy Pattern)**: `RecommendationService` selects a `RecommendationStrategy` implementation at runtime via `selectStrategy(context)` (`PersonalizedRecommendation` when the student has prior loans or explicit `preferredCategories`, `PopularBookRecommendation` for true cold starts) and calls `strategy.recommend(context)` through the common interface.
2. **Runtime Polymorphism (Domain Subtypes)**: `student.canBorrow()` evaluates `isActive()`, whereas `librarian.canBorrow()` always returns `false`; conversely `librarian.canManageInventory()` checks `isActive()`, whereas `student.canManageInventory()` returns `false`.
3. **Compile-Time Method Overloading**:
   - [`SearchService.java`](../backend/src/main/java/com/libra/search/SearchService.java#L29-L39): `search(List<Book>, String)` delegates cleanly to `search(List<Book>, String, int maxResults)`.
   - [`RecommendationService.java`](../backend/src/main/java/com/libra/service/RecommendationService.java#L46-L51): `recommendForStudent(String studentId)` delegates to `recommendForStudent(String studentId, int limit)`.
   - [`AnalyticsResponse.java`](../backend/src/main/java/com/libra/dto/AnalyticsResponse.java): Retains a 15-argument convenience constructor delegating with `heldCopies = 0L` alongside the canonical 16-argument constructor for backwards compatibility.

---

## 3. Composition, Immutability, Generics & Exception Hierarchy

- **Composition & Value Objects**:
  - `Book` composes an immutable `ShelfLocation` (`final class` with custom `equals`/`hashCode` and `formatCoordinates()` formatting `"Floor X · Rack Y · Shelf Z"`).
  - `CirculationCoordinator` composes `LoanTransactionService`, `ReservationTransactionService`, and `ReservationAllocationSupport`, synchronizing access with a fair `ReentrantLock(true)`.
  - `LoanQueryService` composes `LoanRepository`, `BookRepository`, `UserRepository`, `ReservationRepository`, `CirculationCoordinator`, `FineCalculator`, and `LoanMapper`.
- **Generics, Records & Java Collections**:
  - Typed `PageResponse<T>` generic envelope shared across book catalogue, student directory, loans, and reservations.
  - Explicit `Comparator` pipelines across `SearchService.RELEVANCE_COMPARATOR`, `PersonalizedRecommendation`, `PopularBookRecommendation`, `AnalyticsService`, and `LoanQueryService.NEWEST_FIRST`.
  - Bounded `LinkedHashMap<String, AttemptWindow>` LRU caches inside `LoginRateLimiter` with `accessOrder = true` and `removeEldestEntry`.
  - `Set<String>` (`LinkedHashSet`) deduplication for tags/categories and `Map<String, Long>` / `Map<String, Book>` batch lookups eliminating N+1 queries.
- **Typed Domain Exception Hierarchy**:
  - Base abstract `LibraException` (`RuntimeException`) carrying HTTP `HttpStatus`, stable `code`, message, and optional `fieldErrors` map.
  - Subclasses: `ValidationException` (`400`), `ForbiddenException` (`403`), `ResourceNotFoundException` (`404`), `ConflictException` (`409`), `DatabaseUnavailableException` (`503`).
  - [`GlobalExceptionHandler.java`](../backend/src/main/java/com/libra/exception/GlobalExceptionHandler.java) (`@RestControllerAdvice`) maps every domain exception, validation failure, `DuplicateKeyException`, `AccessDeniedException`, `DataAccessResourceFailureException`, and `NoResourceFoundException` to consistent `ErrorResponse` JSON without leaking stack traces.
- **Constructor Dependency Injection**:
  - All Spring services, controllers, components, and runners (`DemoDataInitializer`, `DemoPasswordResetRunner`, `MongoIndexInitializer`) use explicit constructor injection — zero `@Autowired` field injection.
