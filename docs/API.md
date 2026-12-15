# Libra — REST API Contract (the system)

All endpoints are served under `/api` on the same origin as the frontend (`http://localhost:8080` directly or via Vite proxy at `http://localhost:5173/api`).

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

Common error codes: `VALIDATION_ERROR` (400), `UNAUTHENTICATED` (401), `INVALID_CREDENTIALS` (401), `FORBIDDEN` (403), `CSRF_INVALID` (403), `NOT_FOUND` (404), `DUPLICATE_ISBN` (409), `DUPLICATE_EMAIL` (409), `DUPLICATE_STUDENT_CODE` (409), `STOCK_CONFLICT` (409), `BOOK_ARCHIVED` (409), `ROLE_CONFLICT` (409), `DATABASE_UNAVAILABLE` (503).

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
| `POST` | `/api/auth/login` | Public + CSRF | `application/x-www-form-urlencoded` fields `email`, `password`; returns `204` or `401` (`INVALID_CREDENTIALS`) |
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
(`matchType` is `null` when `q` is omitted or blank; `"EXACT"` or `"PARTIAL"` .)

---

## 4. Student Management (Librarian Only)

| Method | Path | Access | Contract |
|---|---|---|---|
| `GET` | `/api/students` | `LIBRARIAN` | Query: `q`, `page`, `size` -> `PageResponse<UserSummary>` |
| `POST` | `/api/students` | `LIBRARIAN` + CSRF | `CreateStudentRequest` -> `201` `UserSummary` |
| `PUT` | `/api/students/{id}` | `LIBRARIAN` + CSRF | `UpdateStudentRequest` (`name`, `department`, `preferredCategories`) -> `200` `UserSummary` |
