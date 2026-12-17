# Libra — REST API Contract

All endpoints are served under `/api` on the same origin as the frontend (`http://localhost:8080` directly in production single-JAR mode or via Vite proxy at `http://localhost:5173/api` during local dev).

- **JSON naming**: `camelCase`
- **Timestamps**: ISO-8601 UTC (`Instant`)
- **Calendar dates**: ISO `YYYY-MM-DD` (`Asia/Kolkata` library zone)
- **Authentication**: Spring Security `HttpSession` cookie (`JSESSIONID`, `HttpOnly`, `SameSite=Lax`) + session-backed CSRF token (`X-CSRF-TOKEN` header on `POST`, `PUT`, `PATCH`, `DELETE`)

---

## Standard Envelopes

### `PageResponse<T>`
Zero-based pagination (`page >= 0`, `size` default `20`, max `50`).

```json
{
  "items": [],
  "page": 0,
  "size": 20,
  "totalItems": 44,
  "totalPages": 3
}
```

### `ErrorResponse`
Returned for all `4xx` / `5xx` errors (no HTML redirects or stack traces).

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Request validation failed.",
  "fieldErrors": {
    "title": "Title is required."
  }
}
```

Common error codes: `VALIDATION_ERROR` (400), `UNAUTHENTICATED` (401), `INVALID_CREDENTIALS` (401), `FORBIDDEN` (403), `CSRF_INVALID` (403), `NOT_FOUND` (404), `DUPLICATE_ISBN` (409), `DUPLICATE_EMAIL` (409), `DUPLICATE_STUDENT_CODE` (409), `STOCK_CONFLICT` (409), `BOOK_ARCHIVED` (409), `BOOK_UNAVAILABLE` (409), `MEMBER_INACTIVE` (409), `LOAN_LIMIT_REACHED` (409), `DUPLICATE_ACTIVE_LOAN` (409), `LOAN_ALREADY_RETURNED` (409), `LOAN_STILL_ACTIVE` (409), `NO_FINE_ASSESSED` (409), `FINE_ALREADY_SETTLED` (409), `RESERVATION_CONFLICT` (409), `RENEWAL_LIMIT_REACHED` (409), `LOAN_OVERDUE` (409), `TRANSACTION_CONFLICT` (409), `ROLE_CONFLICT` (409), `RATE_LIMITED` (429), `DATABASE_UNAVAILABLE` (503).

---

## 1. Health & Readiness

| Method | Path | Access | Response |
|---|---|---|---|
| `GET` | `/api/health` | Public | `200` `{ "status": "UP", "service": "libra-backend", "timestamp": "..." }` |
| `GET` | `/api/health/db` | Public | `200` `{ "status": "UP", "database": "reachable", "code": null, "message": "...", "timestamp": "..." }` or `503` (`DATABASE_UNAVAILABLE`) |

---

## 2. Authentication & CSRF

| Method | Path | Access | Contract |
|---|---|---|---|
| `GET` | `/api/auth/csrf` | Public | `200` `{ "headerName": "X-CSRF-TOKEN", "token": "..." }` with `Cache-Control: no-store` |
| `POST` | `/api/auth/login` | Public + CSRF | `application/x-www-form-urlencoded` fields `email`, `password`; returns `204`, `401` (`INVALID_CREDENTIALS`), or `429` (`RATE_LIMITED` + `Retry-After`) after exceeding bounded failure window |
| `GET` | `/api/auth/me` | Authenticated | `200` `UserSummary`, or `401` (`UNAUTHENTICATED`) |
| `POST` | `/api/auth/logout` | Authenticated + CSRF | `204` invalidating session and clearing `JSESSIONID` |

### `UserSummary`
```json
{
  "id": "user-student-001",
  "name": "Ananya Verma",
  "email": "student@example.test",
  "role": "STUDENT",
  "active": true,
  "department": "Computer Science",
  "studentCode": "STU-2026-001",
  "preferredCategories": ["Programming", "Computer Science"],
  "readingGoal": 12
}
```

### Example Session Login (`curl`)
```bash
# 1. Fetch CSRF token and session cookie
curl -c cookies.txt -s http://localhost:8080/api/auth/csrf

# 2. Submit form-urlencoded login with X-CSRF-TOKEN
curl -b cookies.txt -c cookies.txt -i -X POST http://localhost:8080/api/auth/login \
  -H "X-CSRF-TOKEN: <TOKEN_FROM_STEP_1>" \
  -d "email=librarian@example.test&password=<YOUR_PASSWORD>"

# 3. Fetch rotated CSRF token and current user
curl -b cookies.txt -s http://localhost:8080/api/auth/csrf
curl -b cookies.txt -s http://localhost:8080/api/auth/me
```

---

## 3. Catalogue & Book Management

| Method | Path | Access | Contract |
|---|---|---|---|
| `GET` | `/api/books` | `STUDENT`, `LIBRARIAN` | Query: `q`, `category`, `availableOnly`, `includeArchived` (librarian only), `page`, `size`, `sort=title\|newest\|relevance` -> `PageResponse<BookSearchResult>` |
| `GET` | `/api/books/categories` | `STUDENT`, `LIBRARIAN` | `200` `string[]` of distinct active categories |
| `GET` | `/api/books/summary` | `STUDENT`, `LIBRARIAN` | `200` `CatalogueSummaryResponse` (`activeTitles`, `archivedTitles` for librarian or `null` for student, `totalCopies`, `availableCopies`, `onLoanCopies`, `heldForCollectionCopies`) |
| `GET` | `/api/books/{id}` | `STUDENT`, `LIBRARIAN` | `200` `BookResponse` (archived titles return `404` for students) |
| `POST` | `/api/books` | `LIBRARIAN` + CSRF | `CreateBookRequest` -> `201` `BookResponse` |
| `PUT` | `/api/books/{id}` | `LIBRARIAN` + CSRF | `UpdateBookRequest` (metadata only) -> `200` `BookResponse` |
| `PATCH` | `/api/books/{id}/stock` | `LIBRARIAN` + CSRF | `{ "totalCopies": 5 }` -> `200` `BookResponse` (preserves allocated stock) |
| `DELETE` | `/api/books/{id}` | `LIBRARIAN` + CSRF | Soft archive -> `204` (or `409` if allocated/already archived) |

### `BookSearchResult` & `BookResponse`
```json
{
  "book": {
    "id": "book-001",
    "title": "Effective Java",
    "author": "Joshua Bloch",
    "isbn": "9780134685991",
    "category": "Programming",
    "tags": ["java", "oop", "best practices"],
    "description": "Essential patterns and idioms for writing robust, maintainable Java code.",
    "coverUrl": "https://covers.openlibrary.org/b/isbn/9780134685991-L.jpg?default=false",
    "floor": "1",
    "rack": "PR-01",
    "shelf": "A",
    "totalCopies": 5,
    "availableCopies": 5,
    "archived": false
  },
  "matchType": "EXACT"
}
```
(`matchType` is `null` when `q` is omitted or blank; `"EXACT"`, `"PARTIAL"`, or `"FUZZY"` via Java typo-tolerant search.)

---

## 4. Student Management (Librarian Only)

| Method | Path | Access | Contract |
|---|---|---|---|
| `GET` | `/api/students` | `LIBRARIAN` | Query: `q`, `page`, `size` -> `PageResponse<UserSummary>` |
| `POST` | `/api/students` | `LIBRARIAN` + CSRF | `CreateStudentRequest` -> `201` `UserSummary` |
| `PUT` | `/api/students/{id}` | `LIBRARIAN` + CSRF | `UpdateStudentRequest` (`name`, `department`, `preferredCategories`) -> `200` `UserSummary` |

---

## 5. Circulation, Fines & Dashboard Summary

| Method | Path | Access | Contract |
|---|---|---|---|
| `POST` | `/api/loans/issue` | `LIBRARIAN` + CSRF | `{ "studentId": "...", "bookId": "..." }` -> `201` `LoanResponse` (14-day default due date in `Asia/Kolkata`, atomic copy decrement inside `MongoTransactionManager`) |
| `POST` | `/api/loans/{id}/return` | `LIBRARIAN` + CSRF | No body -> `200` `LoanResponse` (computes `finalFinePaise` at INR 5 / 500 paise per overdue calendar day, restores stock once; `409 LOAN_ALREADY_RETURNED` on repeat return) |
| `POST` | `/api/loans/{id}/settle-fine` | `LIBRARIAN` + CSRF | No body -> `200` `LoanResponse` (marks positive assessed `finalFinePaise` on a returned loan as settled) |
| `GET` | `/api/loans` | `LIBRARIAN` | Query: `status` (`ACTIVE\|RETURNED`), `overdueOnly`, `unsettledFineOnly`, `studentId`, `bookId`, `q`, `page`, `size` -> `PageResponse<LoanResponse>` |
| `GET` | `/api/loans/summary` | `LIBRARIAN` | `200` `CirculationSummaryResponse` (live active/overdue/due-soon/returned loan counts, fine totals, copy stock totals, active student count) |
| `GET` | `/api/loans/me` | `STUDENT` | Query: optional `status` (`ACTIVE\|RETURNED`) -> `200` `LoanResponse[]` newest first, strictly scoped to authenticated student |
| `GET` | `/api/student/dashboard` | `STUDENT` | `200` `StudentDashboardResponse` (`activeLoanCount`, `overdueCount`, `dueSoonCount`, `completedLoanCount`, `currentFinePaise`, `unsettledFinePaise`, `maxActiveLoans`) |

### `LoanResponse`
```json
{
  "id": "loan-002",
  "studentId": "user-student-001",
  "studentName": "Ananya Verma",
  "studentCode": "STU-2026-001",
  "bookId": "book-012",
  "bookTitle": "Operating System Concepts",
  "bookAuthor": "Abraham Silberschatz",
  "issueDate": "2026-11-28",
  "dueDate": "2026-12-12",
  "returnDate": null,
  "status": "ACTIVE",
  "renewalCount": 0,
  "finePaise": 2000,
  "fineSettled": false,
  "fineSettledAt": null,
  "overdue": true,
  "dueSoon": false,
  "overdueDays": 4
}
```

---

## 6. Personalized Recommendations & Library Analytics

| Method | Path | Access | Contract |
|---|---|---|---|
| `GET` | `/api/recommendations` | `STUDENT` | `200` `Recommendation[]` (up to 5 available, non-archived, unborrowed titles selected via `PersonalizedRecommendation` or `PopularBookRecommendation` cold-start fallback) |
| `GET` | `/api/analytics` | `LIBRARIAN` | `200` `AnalyticsResponse` (server-computed inventory, loan/fine metrics, 7-day zero-filled `Asia/Kolkata` borrowing trend, category demand, and top 5 borrowed titles including archived historical titles) |

### `Recommendation`
```json
{
  "book": {
    "id": "book-007",
    "title": "Clean Code",
    "author": "Robert C. Martin",
    "isbn": "9780132350884",
    "category": "Programming",
    "tags": ["java", "clean-code"],
    "description": "A Handbook of Agile Software Craftsmanship.",
    "coverUrl": "https://covers.openlibrary.org/b/isbn/9780132350884-L.jpg?default=false",
    "floor": "1",
    "rack": "PR-02",
    "shelf": "B",
    "totalCopies": 4,
    "availableCopies": 3,
    "archived": false
  },
  "score": 8,
  "reasons": [
    "Matches your Programming history",
    "Popular among students in the library",
    "Shares the java topic you have borrowed before"
  ]
}
```

### `AnalyticsResponse`
```json
{
  "activeTitles": 45,
  "totalCopies": 180,
  "availableCopies": 161,
  "heldCopies": 0,
  "borrowedCopies": 19,
  "activeLoans": 19,
  "dueSoonLoans": 3,
  "activeStudents": 12,
  "overdueLoans": 4,
  "returnedLoans": 42,
  "assessedFinePaise": 14500,
  "unsettledFinePaise": 6500,
  "settledFinePaise": 8000,
  "dailyBorrowing": [
    { "date": "2026-12-10", "count": 0 },
    { "date": "2026-12-11", "count": 2 }
  ],
  "categoryDemand": [
    { "category": "Programming", "count": 24 }
  ],
  "topBooks": [
    {
      "bookId": "book-001",
      "title": "Effective Java",
      "author": "Joshua Bloch",
      "category": "Programming",
      "archived": false,
      "count": 8
    }
  ]
}
```

---

## 7. Smart Reservations, Loan Renewals, Notifications & Reading Insights

| Method | Path | Access | Contract |
|---|---|---|---|
| `POST` | `/api/reservations` | `STUDENT` + CSRF | `{ "bookId": "..." }` -> `201 ReservationResponse` (requires `availableCopies == 0`, active student & book, no active loan/reservation on same title) |
| `GET` | `/api/reservations/me` | `STUDENT` | `200 ReservationResponse[]` (own reservations sorted `READY` -> `WAITING` -> history, with computed 1-based `waitingPosition` when `WAITING`) |
| `DELETE` | `/api/reservations/{id}` | Owning `STUDENT` + CSRF | `204` cancels `WAITING` or `READY`; rejects non-owners (`403 FORBIDDEN`) and closed holds (`409 RESERVATION_CONFLICT`); cancelling `READY` immediately reallocates or restores free stock |
| `GET` | `/api/reservations` | `LIBRARIAN` | Query: `bookId`, `status`, `q`, `page`, `size` -> `200 PageResponse<ReservationResponse>` |
| `POST` | `/api/loans/{id}/renew` | `LIBRARIAN` + CSRF | No body -> `200 LoanResponse` (`+7` days once per active non-overdue loan with no other student's active reservation; inventory unchanged) |
| `GET` | `/api/notifications/me` | `STUDENT` | `200 NotificationResponse[]` derived alerts with stable IDs (`overdue:<loanId>`, `due:<loanId>`, `ready:<reservationId>`) |
| `GET` | `/api/reading-insights/me` | `STUDENT` | `200 ReadingInsightsResponse` (`year`, `completedThisYear`, `totalCompletedLoans`, `activeLoans`, `readingGoal`, `goalProgressPercent`, `preferredCategories`, `categoryCounts`) |
| `PATCH` | `/api/students/me/preferences` | `STUDENT` + CSRF | `{ "preferredCategories"?: string[], "readingGoal"?: 1..100 }` -> `200 UserSummary` (updates own preferences and goal cleanly) |

### `ReservationResponse`
```json
{
  "id": "res-001",
  "studentId": "user-student-001",
  "studentName": "Ananya Verma",
  "studentCode": "STU-2026-001",
  "bookId": "book-015",
  "bookTitle": "Structure and Interpretation of Computer Programs",
  "bookAuthor": "Harold Abelson & Gerald Sussman",
  "status": "READY",
  "createdAt": "2026-12-16T10:00:00Z",
  "readyUntil": "2026-12-18T10:00:00Z",
  "updatedAt": "2026-12-16T10:15:00Z",
  "waitingPosition": null
}
```

### `NotificationResponse` & `ReadingInsightsResponse`
```json
{
  "id": "ready:res-001",
  "type": "RESERVATION_READY",
  "title": "Reservation ready: Structure and Interpretation of Computer Programs",
  "message": "A returned copy is held at the circulation desk. Collect before the 48-hour hold expires on 2026-12-18.",
  "relatedId": "res-001",
  "bookId": "book-015",
  "bookTitle": "Structure and Interpretation of Computer Programs",
  "relevantDate": "2026-12-18",
  "timestamp": "2026-12-18T10:00:00Z",
  "actionRoute": "/app/my-reservations"
}
```
```json
{
  "year": 2026,
  "completedThisYear": 4,
  "totalCompletedLoans": 6,
  "activeLoans": 2,
  "readingGoal": 12,
  "goalProgressPercent": 33,
  "preferredCategories": ["Programming", "Computer Science"],
  "categoryCounts": [
    { "category": "Programming", "count": 5 }
  ]
}
```

---

## 8. Live Verification Notes (2026-12-17)

- Verified against live Spring Boot + MongoDB Atlas (`libra_db` and isolated `libra_test`) across `default` and `prod` single-JAR modes and Vite dev proxy (`http://localhost:5173/api`).
- Confirmed absence of `passwordHash` and secret fields across `/api/auth/me`, `/api/students`, `/api/loans`, and `/api/books`, bounded `[1..100]` validation on `PATCH /api/students/me/preferences`, `403` isolation across roles and student resources, `404 NOT_FOUND` JSON error formatting, `429 RATE_LIMITED` + `Retry-After` expiry recovery, and `Secure; HttpOnly; SameSite=Lax` session cookies under `prod` with `X-Forwarded-Proto: https`.
