# Libra — Evaluation & Demonstration Guide

This walkthrough covers all core library, circulation, reservation, recommendation, and analytics workflows cleanly using seeded synthetic accounts (`DemoDataInitializer`). Passwords are never stored in documentation or source control; supply or reset them privately using local environment variables (`LIBRA_LIBRARIAN_PASSWORD`, `LIBRA_STUDENT_PASSWORD`).

---

## 1. Prerequisites Before Live Demo

1. Set authorized `MONGODB_URI` pointing to `libra_db` (or a dedicated demo DB) in your terminal environment.
2. If running against an empty database for the first time, set `LIBRA_SEED_ENABLED=true`, `LIBRA_LIBRARIAN_PASSWORD`, and `LIBRA_STUDENT_PASSWORD` (>= 10 characters each) for initial startup, then reset `LIBRA_SEED_ENABLED=false` for normal runs.
3. Access the running app via `http://localhost:5173` (Vite dev) or `http://localhost:8080` (packaged single-JAR), or your HTTPS hosting URL if deployed.

---

## 2. Public & Theme Verification

1. Open `/` (`LandingPage`) and `/#/about` (`AboutPage`): verify the editorial `#F7F6F2` warm ivory / `#263F35` forest-green design, live catalogue metrics summary without developer showcase text or placeholder cards, and responsive desktop (`1440px`) + mobile (`375px`) layouts.
2. Toggle light/dark mode (`ThemeToggle` in header): verify `data-theme="dark"` persists across reloads via `localStorage` (`libra-theme`).
3. Visit `/#/login`: submit bad credentials to observe generic `401` (`INVALID_CREDENTIALS`), confirm account existence is never leaked, and confirm normal sign-in clears per-account failures while repeated failures trigger `429` (`RATE_LIMITED`).

---

## 3. Student Demonstration Flow (`student@example.test`)

1. **Workspace Dashboard (`/#/app/dashboard`)**:
   - Inspect personal KPIs (`activeLoanCount`, `overdueCount`, `dueSoonCount`, `completedLoanCount`, `currentFinePaise`, `unsettledFinePaise`, max limit `3`).
   - Review up to 5 explainable cards in **Recommended for you**, including plain-language reasons (`"Matches your Programming history"`, etc.) without fabricated scores or ML claims.
2. **Typo-Tolerant Catalogue & Locator (`/#/app/books`, `/#/app/books/:id`)**:
   - Search `"Pythn Programing"` -> finds `Python Programming` tagged as **Similar match** (`FUZZY`).
   - Search `"Algrithms"` -> finds `Introduction to Algorithms` (`FUZZY`).
   - Search `"Jvaa"` -> finds Java titles via adjacent-transposition Damerau-Levenshtein matching.
   - Search exact ISBN (`9780134685991`) -> exact `EXACT` hit; tweak 1 digit (`9780134685992`) -> `0` results (fuzzy ISBN matching disabled).
   - Open any book detail page to inspect physical location (`Floor · Rack · Shelf`) and availability.
3. **Loans & Reservations (`/#/app/my-loans`, `/#/app/my-reservations`)**:
   - Inspect `ACTIVE` and `RETURNED` tabs with `Asia/Kolkata` calendar due dates and `₹5/day` fines.
   - Open an unavailable book (`availableCopies == 0`), click **Reserve Next Copy**, verify `Waiting` status with 1-based queue position on `/#/app/my-reservations`, and test cancellation (`DELETE /api/reservations/{id}`).
4. **Derived Notification Centre (`/#/app/notifications`) & Reading Insights (`/#/app/insights`)**:
   - Review mutually exclusive `overdue:`, `due:`, and valid `ready:` alerts; dismiss one alert and confirm it stays dismissed for the session (`sessionStorage`) without affecting backend state and resets cleanly on logout.
   - Inspect `completedThisYear` completed-loan terminology, category preferences, and update the annual completed-loan goal (`1–100`) and preferred subjects via `PATCH /api/students/me/preferences`; verify recommendations react to saved categories cleanly.

---

## 4. Librarian Demonstration Flow (`librarian@example.test`)

1. **Librarian Overview & Analytics (`/#/admin/dashboard`, `/#/admin/analytics`)**:
   - Verify real MongoDB counts for active titles, physical copies (`availableCopies`, `heldCopies`, `borrowedCopies`), overdue/due-soon loans, and settled vs. unsettled fines.
   - Inspect the 7-day zero-filled `Asia/Kolkata` borrowing chart, category demand bar chart, and Top 5 borrowed titles table (retaining archived historical loans).
2. **Circulation, Renewals & Fine Settlement (`/#/admin/loans`)**:
   - Issue a book (`POST /api/loans/issue`) and confirm stock decrements atomically.
   - Attempt a duplicate active loan on the same title or exceeding 3 loans -> confirm `409` error feedback.
   - Renew an eligible active loan (`POST /api/loans/{id}/renew`) -> extends `dueDate` by `+7` days cleanly (`renewalCount = 1`) without mutating stock, then confirm a second renewal or renewal blocked by another student's active reservation returns `409`.
   - Return an overdue loan (`POST /api/loans/{id}/return`) -> freezes `finalFinePaise` and settles via `POST /api/loans/{id}/settle-fine`.
3. **Reservation Hold Allocation (`/#/admin/reservations`)**:
   - Return a copy with an eligible `WAITING` student -> observe automatic transition to `READY` (`48`-hour hold) while `availableCopies` stays unchanged (`totalCopies = availableCopies + activeLoans + readyHolds`).
   - Issue the held copy to that student -> `READY` becomes `FULFILLED` cleanly.
4. **Catalogue & Student Administration (`/#/admin/books`, `/#/admin/students`)**:
   - Create/edit a title, adjust total copies above allocated count (`409 STOCK_CONFLICT` if lower), attempt archiving with an active loan/hold (`409`), and create a new student with normalized unique `studentCode` and validated initial password.
