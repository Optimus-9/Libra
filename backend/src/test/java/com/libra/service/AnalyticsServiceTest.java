package com.libra.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.libra.dto.AnalyticsResponse;
import com.libra.dto.DailyBorrowingPoint;
import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import com.libra.model.Role;
import com.libra.model.ShelfLocation;
import com.libra.model.User;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.ReservationRepository;
import com.libra.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AnalyticsServiceTest {

    private static final ZoneId KOLKATA = ZoneId.of("Asia/Kolkata");
    // 2026-12-16 20:00Z -> 2026-12-17 01:30 IST (tests Asia/Kolkata boundary!)
    private static final Instant NOW = Instant.parse("2026-12-16T20:00:00Z");

    private BookRepository bookRepository;
    private LoanRepository loanRepository;
    private UserRepository userRepository;
    private ReservationRepository reservationRepository;
    private CirculationCoordinator circulationCoordinator;
    private AnalyticsService analyticsService;

    @BeforeEach
    void setUp() {
        bookRepository = mock(BookRepository.class);
        loanRepository = mock(LoanRepository.class);
        userRepository = mock(UserRepository.class);
        reservationRepository = mock(ReservationRepository.class);
        circulationCoordinator = mock(CirculationCoordinator.class);
        FineCalculator fineCalculator = new FineCalculator(Clock.fixed(NOW, KOLKATA));
        analyticsService = new AnalyticsService(
                bookRepository,
                loanRepository,
                userRepository,
                reservationRepository,
                circulationCoordinator,
                fineCalculator);
    }

    @Test
    void emptyHistoryYieldsZerosZeroFilledSevenDaysAndEmptyLists() {
        when(bookRepository.findAll()).thenReturn(List.of());
        when(loanRepository.findAll()).thenReturn(List.of());
        when(userRepository.findAll()).thenReturn(List.of());

        AnalyticsResponse response = analyticsService.getAnalytics();

        assertEquals(0L, response.activeTitles());
        assertEquals(0L, response.totalCopies());
        assertEquals(0L, response.availableCopies());
        assertEquals(0L, response.borrowedCopies());
        assertEquals(0L, response.activeLoans());
        assertEquals(0L, response.overdueLoans());
        assertEquals(0L, response.activeStudents());
        assertEquals(0L, response.assessedFinePaise());
        assertTrue(response.categoryDemand().isEmpty());
        assertTrue(response.topBooks().isEmpty());

        // Asia/Kolkata date is 2026-12-17; 7 oldest-first days: Dec 11 .. Dec 17
        assertEquals(7, response.dailyBorrowing().size());
        assertEquals(LocalDate.of(2026, 12, 11), response.dailyBorrowing().get(0).date());
        assertEquals(LocalDate.of(2026, 12, 17), response.dailyBorrowing().get(6).date());
        assertTrue(response.dailyBorrowing().stream().allMatch(p -> p.count() == 0L));
    }

    @Test
    void computesExactCountsSevenDayZeroFillArchivedTopBooksAndAssessedFinalFines() {
        User stu1 = User.createStudent("stu-1", "s1@example.test", "Ananya", "hash", "CS", "S-1", List.of(), NOW);
        User stu2 = User.createStudent("stu-2", "s2@example.test", "Aarav", "hash", "Math", "S-2", List.of(), NOW);
        User inactive = new User("stu-3", "off@example.test", "Off", "hash", Role.STUDENT, false, "CS", "S-3", List.of(), 12, NOW);
        User lib = User.createLibrarian("lib-1", "lib@example.test", "Meera", "hash", "Central", NOW);

        Book b1 = book("book-1", "Effective Java", "Programming", 5, 3, false);
        Book b2 = book("book-2", "Python Programming", "Programming", 4, 4, false);
        Book b3 = book("book-3", "Algorithms", "Computer Science", 3, 2, false);
        Book archived = book("book-arch", "Legacy Systems", "Computer Science", 1, 1, true);
        Book b4 = book("book-4", "The Guide", "Literature", 2, 2, false);
        Book b5 = book("book-5", "Cosmos", "Science", 2, 2, false);
        Book b6 = book("book-6", "Deep Work", "Self-development", 2, 2, false);

        // Today in Asia/Kolkata = 2026-12-17
        // Window = 2026-12-11 .. 2026-12-17
        List<Loan> loans = List.of(
                // Active overdue (due Dec 10, today Dec 17 -> overdue; NOT added to assessedFinePaise)
                Loan.issue("l-1", "stu-1", "book-1", LocalDate.of(2026, 11, 26), LocalDate.of(2026, 12, 10), "lib-1", NOW),
                // Active due-soon (due Dec 18) issued Dec 14
                Loan.issue("l-2", "stu-2", "book-1", LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 18), "lib-1", NOW),
                // Active on-time issued today Dec 17
                Loan.issue("l-3", "stu-1", "book-3", LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 31), "lib-1", NOW),
                // Returned with unsettled fine 1500 paise, issued Dec 17
                returnedLoan("l-4", "stu-2", "book-1", LocalDate.of(2026, 12, 17), 1500L, false),
                // Returned with settled fine 500 paise, issued Dec 11
                returnedLoan("l-5", "stu-1", "book-arch", LocalDate.of(2026, 12, 11), 500L, true),
                // Historical loans on archived title + b2 + b3 + b4 + b5 + b6 (outside 7-day window; Dec 10 is exact 8-days-ago cutoff!)
                returnedLoan("l-6", "stu-2", "book-arch", LocalDate.of(2026, 12, 10), 0L, true),
                returnedLoan("l-7", "stu-1", "book-2", LocalDate.of(2026, 11, 2), 0L, true),
                returnedLoan("l-8", "stu-2", "book-4", LocalDate.of(2026, 11, 3), 0L, true),
                returnedLoan("l-9", "stu-1", "book-5", LocalDate.of(2026, 11, 4), 0L, true),
                returnedLoan("l-10", "stu-2", "book-6", LocalDate.of(2026, 11, 5), 0L, true));

        when(bookRepository.findAll()).thenReturn(List.of(b1, b2, b3, archived, b4, b5, b6));
        when(loanRepository.findAll()).thenReturn(loans);
        when(userRepository.findAll()).thenReturn(List.of(stu1, stu2, inactive, lib));

        AnalyticsResponse res = analyticsService.getAnalytics();

        assertEquals(6L, res.activeTitles()); // excludes archived
        assertEquals(18L, res.totalCopies()); // 5+4+3+2+2+2
        assertEquals(15L, res.availableCopies()); // 3+4+2+2+2+2
        assertEquals(3L, res.borrowedCopies());
        assertEquals(2L, res.activeStudents());
        assertEquals(3L, res.activeLoans());
        assertEquals(1L, res.overdueLoans());
        assertEquals(1L, res.dueSoonLoans());
        assertEquals(7L, res.returnedLoans());
        assertEquals(2000L, res.assessedFinePaise()); // 1500 + 500 only on returned loans
        assertEquals(1500L, res.unsettledFinePaise());
        assertEquals(500L, res.settledFinePaise());

        // 7-day trend: Dec 11 (1), Dec 12 (0), Dec 13 (0), Dec 14 (1), Dec 15 (0), Dec 16 (0), Dec 17 (2)
        List<DailyBorrowingPoint> trend = res.dailyBorrowing();
        assertEquals(7, trend.size());
        assertEquals(1L, trend.get(0).count());
        assertEquals(0L, trend.get(1).count());
        assertEquals(0L, trend.get(2).count());
        assertEquals(1L, trend.get(3).count());
        assertEquals(0L, trend.get(4).count());
        assertEquals(0L, trend.get(5).count());
        assertEquals(2L, trend.get(6).count());

        // Category demand includes historical archived book's CS loans (book-1=3 + book-2=1 -> Programming=4; book-arch=2 + book-3=1 -> CS=3)
        assertEquals("Programming", res.categoryDemand().get(0).category());
        assertEquals(4L, res.categoryDemand().get(0).count());
        assertEquals("Computer Science", res.categoryDemand().get(1).category());
        assertEquals(3L, res.categoryDemand().get(1).count());

        // Top 5 titles include archived title, deterministic tie-breaking by title asc -> bookId asc
        assertEquals(5, res.topBooks().size());
        assertEquals("book-1", res.topBooks().get(0).bookId());
        assertEquals(3L, res.topBooks().get(0).count());
        assertFalse(res.topBooks().get(0).archived());

        assertEquals("book-arch", res.topBooks().get(1).bookId());
        assertEquals(2L, res.topBooks().get(1).count());
        assertTrue(res.topBooks().get(1).archived());

        // Remaining 1-loan ties sorted alphabetically: Algorithms (book-3), Cosmos (book-5), Deep Work (book-6)
        assertEquals(
                List.of("Algorithms", "Cosmos", "Deep Work"),
                res.topBooks().subList(2, 5).stream().map(b -> b.title()).toList());
    }

    @Test
    void toleratesLoanReferencingMissingBookMetadata() {
        Loan orphan = Loan.issue(
                "l-orphan",
                "stu-1",
                "missing-book",
                LocalDate.of(2026, 12, 16),
                LocalDate.of(2026, 12, 30),
                "lib-1",
                NOW);
        when(bookRepository.findAll()).thenReturn(List.of());
        when(loanRepository.findAll()).thenReturn(List.of(orphan));
        when(userRepository.findAll()).thenReturn(List.of());

        AnalyticsResponse res = analyticsService.getAnalytics();
        verify(circulationCoordinator).reconcileExpiredReservationsIfAny();
        assertEquals(1L, res.activeLoans());
        assertTrue(res.categoryDemand().isEmpty());
        assertEquals(1, res.topBooks().size());
        assertEquals("Unknown Title", res.topBooks().get(0).title());
        assertEquals(1L, res.topBooks().get(0).count());
    }

    @Test
    void countsReadyReservationHoldsSeparatelyFromBorrowedCopies() {
        Book active = book("b-1", "Clean Architecture", "Architecture", 3, 1, false);
        Book archived = book("b-arch", "Old Book", "History", 2, 0, true);
        Reservation activeReady = new Reservation(
                "res-1", "stu-1", "b-1", ReservationStatus.READY, NOW, NOW.plusSeconds(3600), NOW);
        Reservation archivedReady = new Reservation(
                "res-2", "stu-2", "b-arch", ReservationStatus.READY, NOW, NOW.plusSeconds(3600), NOW);
        Loan activeLoan = Loan.issue(
                "l-1",
                "stu-2",
                "b-1",
                LocalDate.of(2026, 12, 16),
                LocalDate.of(2026, 12, 30),
                "lib-1",
                NOW);

        when(bookRepository.findAll()).thenReturn(List.of(active, archived));
        when(loanRepository.findAll()).thenReturn(List.of(activeLoan));
        when(userRepository.findAll()).thenReturn(List.of());
        when(reservationRepository.findByStatus(ReservationStatus.READY))
                .thenReturn(List.of(activeReady, archivedReady));

        AnalyticsResponse res = analyticsService.getAnalytics();

        verify(circulationCoordinator).reconcileExpiredReservationsIfAny();
        assertEquals(3L, res.totalCopies());
        assertEquals(1L, res.availableCopies());
        assertEquals(1L, res.heldCopies());
        assertEquals(1L, res.borrowedCopies());
    }

    private static Book book(
            String id, String title, String category, int total, int available, boolean archived) {
        return new Book(
                id,
                title,
                "Author",
                null,
                category,
                List.of(),
                "Description for " + title,
                null,
                new ShelfLocation("1", "R-01", "A"),
                total,
                available,
                archived,
                NOW,
                NOW);
    }

    private static Loan returnedLoan(
            String id, String studentId, String bookId, LocalDate issueDate, long finalFinePaise, boolean settled) {
        return new Loan(
                id,
                studentId,
                bookId,
                issueDate,
                issueDate.plusDays(14),
                issueDate.plusDays(14),
                LoanStatus.RETURNED,
                0,
                finalFinePaise,
                settled,
                settled && finalFinePaise > 0 ? NOW : null,
                settled && finalFinePaise > 0 ? "lib-1" : null,
                "lib-1",
                "lib-1",
                NOW);
    }
}
