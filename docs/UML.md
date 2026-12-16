# Libra — UML & Architecture Diagrams

All diagrams below reflect the verified Java 21, Spring Boot 4.1.3, React, and MongoDB implementation.

---

## 1. Domain, OOP Hierarchy & Service Class Diagram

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

  class User {
    -String id
    -String email
    -Role role
    -boolean active
    -int readingGoal
    +toDomainMember() LibraryMember
  }
  User ..> LibraryMember

  class ShelfLocation {
    <<final>>
    -String floor
    -String rack
    -String shelf
    +formatCoordinates() String
  }
  class Book {
    -String id
    -String title
    -String category
    -ShelfLocation shelfLocation
    -int totalCopies
    -int availableCopies
    -boolean archived
    +adjustStock(int, int, Instant)
    +checkoutCopy(Instant)
    +checkinCopy(Instant)
    +archive(int, Instant)
  }
  Book *-- ShelfLocation

  class Loan {
    -String id
    -String studentId
    -String bookId
    -LocalDate issueDate
    -LocalDate dueDate
    -LoanStatus status
    -int renewalCount
    -long finalFinePaise
    -boolean fineSettled
    +markReturned(LocalDate, long, String)
    +renew(LocalDate) LocalDate
    +settleFine(String, Instant)
  }
  class Reservation {
    -String id
    -String studentId
    -String bookId
    -ReservationStatus status
    -Instant createdAt
    -Instant readyUntil
    +markReady(Instant, Instant)
    +markFulfilled(Instant)
    +cancel(Instant)
    +expire(Instant)
  }
  User "1" --> "0..*" Loan : borrows
  Book "1" --> "0..*" Loan : referenced by
  User "1" --> "0..*" Reservation : queues
  Book "1" --> "0..*" Reservation : queued for

  class RecommendationStrategy {
    <<interface>>
    +recommend(RecommendationContext) List~Recommendation~
  }
  class PersonalizedRecommendation
  class PopularBookRecommendation
  RecommendationStrategy <|.. PersonalizedRecommendation
  RecommendationStrategy <|.. PopularBookRecommendation

  class CirculationCoordinator {
    -ReentrantLock mutationLock
    +issueBook(String, IssueLoanRequest) LoanResponse
    +returnBook(String, String) LoanResponse
    +renewLoan(String, String) LoanResponse
    +createReservation(String, String) ReservationResponse
    +cancelReservation(String, String) void
  }
  CirculationCoordinator --> LoanTransactionService
  CirculationCoordinator --> ReservationTransactionService
  CirculationCoordinator --> ReservationAllocationSupport
```

---

## 2. System Use-Case Diagram

```mermaid
flowchart LR
  guest(("Unauthenticated Visitor"))
  student(("Student"))
  librarian(("Librarian"))

  uc_health(["View Health & Landing Pages"])
  uc_login(["Sign In with CSRF & Session"])
  uc_browse(["Browse & Typo-Tolerant Search"])
  uc_loc(["Inspect Shelf Location & Details"])
  uc_recs(["View Explainable Recommendations"])
  uc_loans(["View Active Loans & Accrued Fines"])
  uc_res(["Reserve Unavailable Title / Cancel Hold"])
  uc_alerts(["View & Dismiss In-App Alerts"])
  uc_insights(["Track Reading Goal & Preferences"])
  uc_books(["Add, Edit, Adjust Stock & Archive Books"])
  uc_students(["Create & Edit Student Accounts"])
  uc_circ(["Issue, Return, Renew & Settle Fines"])
  uc_queue(["Monitor FIFO Reservation Queue"])
  uc_analytics(["Inspect 7-Day Trend & Category Analytics"])

  guest --> uc_health
  guest --> uc_login

  student --> uc_login
  student --> uc_browse
  student --> uc_loc
  student --> uc_recs
  student --> uc_loans
  student --> uc_res
  student --> uc_alerts
  student --> uc_insights

  librarian --> uc_login
  librarian --> uc_browse
  librarian --> uc_loc
  librarian --> uc_books
  librarian --> uc_students
  librarian --> uc_circ
  librarian --> uc_queue
  librarian --> uc_analytics
```

---

## 3. Sequence Diagram — Login (with CSRF & Rate Limiting) & Book Return Reallocation

```mermaid
sequenceDiagram
  autonumber
  actor Browser as Browser (React / Axios)
  participant RL as LoginRateLimitFilter
  participant SEC as Spring Security FormLogin
  participant DB as MongoDB Atlas

  Browser->>SEC: GET /api/auth/csrf
  SEC-->>Browser: 200 OK (X-CSRF-TOKEN, Cache-Control: no-store)
  Browser->>RL: POST /api/auth/login (X-CSRF-TOKEN, form email + password)
  RL->>RL: checkAllowed(remoteAddr, normalizedEmail)
  alt Exceeds 5 account or 15 IP failures in 300s
    RL-->>Browser: 429 Too Many Requests (RATE_LIMITED + Retry-After)
  else Allowed
    RL->>SEC: Proceed to UsernamePasswordAuthenticationFilter
    SEC->>DB: findByEmail(normalizedEmail) & BCrypt verify
    alt Invalid credentials or inactive user
      SEC->>RL: recordFailure(remoteAddr, email)
      SEC-->>Browser: 401 INVALID_CREDENTIALS JSON
    else Authenticated
      SEC->>RL: recordSuccess(remoteAddr, email)
      SEC-->>Browser: 204 No Content (JSESSIONID cookie)
    end
  end

  Note over Browser,DB: Librarian Returns Book Triggering FIFO Hold Allocation
  Browser->>SEC: POST /api/loans/{id}/return (LIBRARIAN + CSRF)
  SEC->>DB: CirculationCoordinator lock -> @Transactional returnBook()
  DB->>DB: Compute fine in Asia/Kolkata & mark loan RETURNED
  DB->>DB: Expire stale READY holds, allocate copy to oldest eligible WAITING reservation (48h hold)
  DB->>DB: Verify availableCopies + activeLoans + readyHolds == totalCopies
  SEC-->>Browser: 200 LoanResponse JSON
```

---

## 4. Production Single-JAR Deployment Architecture

```mermaid
flowchart TD
  U["Browser Client (HTTPS / HashRouter /#/)"] -->|"Same-origin HTTP/REST /api/* & static /"| SB["Spring Boot 4.1.3 Embedded Tomcat (Java 21 JRE)"]
  SB -->|"GET /, /index.html, /assets/**, /favicon.svg"| STATIC["Embedded React Production Bundle (BOOT-INF/classes/static)"]
  SB -->|"/api/auth/login, /api/** security chain"| FILTER["CSRF + LoginRateLimitFilter + Session Auth"]
  FILTER --> CTRL["Thin REST Controllers"]
  CTRL --> COORD["CirculationCoordinator / Java Intelligent Services"]
  COORD --> REPO["Spring Data Repositories & MongoTemplate"]
  REPO -->|"TLS 1.3 + Default SCRAM + Transactions"| ATLAS[("MongoDB Atlas LibraCluster / libra_db")]
```

---

## 5. Smart Reservation Lifecycle State Diagram

```mermaid
stateDiagram-v2
  [*] --> WAITING : Student reserves title when availableCopies == 0
  WAITING --> READY : Copy returned or READY hold cancelled/expired -> FIFO promotion (+48h hold)
  WAITING --> CANCELLED : Owning student cancels before allocation
  READY --> FULFILLED : Librarian issues copy to holding student
  READY --> CANCELLED : Owning student cancels hold -> immediately reallocate or restore copy
  READY --> EXPIRED : Current Instant >= readyUntil (reconciled on demand or scheduler) -> reallocate or restore copy
  FULFILLED --> [*]
  CANCELLED --> [*]
  EXPIRED --> [*]
```
