package com.libra.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.libra.dto.ReadingInsightsResponse;
import com.libra.exception.ConflictException;
import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import com.libra.model.ShelfLocation;
import com.libra.model.User;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReadingInsightsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T08:00:00Z");
    private static final ZoneId KOLKATA = ZoneId.of("Asia/Kolkata");

    private UserRepository userRepository;
    private LoanRepository loanRepository;
    private BookRepository bookRepository;
    private ReadingInsightsService insightsService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        loanRepository = mock(LoanRepository.class);
        bookRepository = mock(BookRepository.class);
        Clock fixedClock = Clock.fixed(NOW, KOLKATA);
        insightsService = new ReadingInsightsService(
                userRepository, loanRepository, bookRepository, new FineCalculator(fixedClock));
    }

    @Test
    void countsOnlyCurrentYearReturnedLoansComputesProgressAndAggregatesCategoryHistory() {
        User student = User.createStudent(
                "stu-1",
                "stu@example.test",
                "Ananya",
                "hash",
                "CS",
                "STU-01",
                List.of("Programming", "Mathematics"),
                NOW);
        student.updateSelfPreferences(null, 4);

        Loan thisYear1 = returnedLoan("l-2026-a", "stu-1", "b-prog-1", LocalDate.of(2026, 2, 10));
        Loan thisYear2 = returnedLoan("l-2026-b", "stu-1", "b-prog-2", LocalDate.of(2026, 11, 20));
        Loan prevYear = returnedLoan("l-2025", "stu-1", "b-arch-cs", LocalDate.of(2025, 12, 20));
        Loan activeLoan = Loan.issue(
                "l-active", "stu-1", "b-math", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 24), "lib-1", NOW);

        when(userRepository.findById("stu-1")).thenReturn(Optional.of(student));
        when(loanRepository.findByStudentIdOrderByIssueDateDescCreatedAtDesc("stu-1"))
                .thenReturn(List.of(activeLoan, thisYear2, thisYear1, prevYear));
        when(bookRepository.findAll()).thenReturn(List.of(
                book("b-prog-1", "Effective Java", "Programming", false),
                book("b-prog-2", "Clean Code", "Programming", false),
                book("b-arch-cs", "Legacy Compilers", "Computer Science", true),
                book("b-math", "Linear Algebra", "Mathematics", false)));

        ReadingInsightsResponse res = insightsService.getInsightsForStudent("stu-1");

        assertEquals(2026, res.year());
        assertEquals(2L, res.completedThisYear());
        assertEquals(3L, res.totalCompletedLoans());
        assertEquals(1L, res.activeLoans());
        assertEquals(4, res.readingGoal());
        assertEquals(50, res.goalProgressPercent());
        assertEquals(List.of("Programming", "Mathematics"), res.preferredCategories());
        assertEquals("Programming", res.categoryCounts().get(0).category());
        assertEquals(2L, res.categoryCounts().get(0).count());

        User librarian = User.createLibrarian("lib-1", "lib@example.test", "Meera", "hash", "Central", NOW);
        when(userRepository.findById("lib-1")).thenReturn(Optional.of(librarian));
        assertThrows(ConflictException.class, () -> insightsService.getInsightsForStudent("lib-1"));
    }

    private static Book book(String id, String title, String category, boolean archived) {
        return new Book(
                id,
                title,
                "Author",
                null,
                category,
                List.of("tag"),
                "Description for " + title,
                null,
                new ShelfLocation("1", "R-1", "A"),
                3,
                2,
                archived,
                NOW,
                NOW);
    }

    private static Loan returnedLoan(String id, String studentId, String bookId, LocalDate returnDate) {
        LocalDate issue = returnDate.minusDays(10);
        return new Loan(
                id,
                studentId,
                bookId,
                issue,
                issue.plusDays(14),
                returnDate,
                LoanStatus.RETURNED,
                0,
                0L,
                true,
                null,
                null,
                "lib-1",
                "lib-1",
                NOW);
    }
}
