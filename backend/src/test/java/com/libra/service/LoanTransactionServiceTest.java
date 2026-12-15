package com.libra.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.libra.dto.IssueLoanRequest;
import com.libra.dto.LoanResponse;
import com.libra.exception.ConflictException;
import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import com.libra.model.ShelfLocation;
import com.libra.model.User;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.UserRepository;
import com.mongodb.client.result.UpdateResult;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

class LoanTransactionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T06:00:00Z");
    private static final ZoneId KOLKATA = ZoneId.of("Asia/Kolkata");

    private BookRepository bookRepository;
    private UserRepository userRepository;
    private LoanRepository loanRepository;
    private MongoTemplate mongoTemplate;
    private LoanTransactionService service;
    private CirculationCoordinator coordinator;

    private User librarian;
    private User activeStudent;
    private Book availableBook;

    @BeforeEach
    void setUp() {
        bookRepository = mock(BookRepository.class);
        userRepository = mock(UserRepository.class);
        loanRepository = mock(LoanRepository.class);
        mongoTemplate = mock(MongoTemplate.class);
        Clock clock = Clock.fixed(NOW, KOLKATA);
        FineCalculator fineCalculator = new FineCalculator(clock);
        service = new LoanTransactionService(
                bookRepository,
                userRepository,
                loanRepository,
                mongoTemplate,
                fineCalculator,
                new LoanMapper(fineCalculator),
                clock);
        coordinator = new CirculationCoordinator(service);

        librarian = User.createLibrarian(
                "lib-1", "lib@example.test", "Meera", "hash", "Central", NOW);
        activeStudent = User.createStudent(
                "stu-1", "stu@example.test", "Ananya", "hash", "CS", "STU-01", List.of(), NOW);
        availableBook = new Book(
                "book-1",
                "Effective Java",
                "Joshua Bloch",
                "9780134685991",
                "Programming",
                List.of("java"),
                "Essential Java patterns.",
                null,
                new ShelfLocation("1", "PR-01", "A"),
                3,
                3,
                false,
                NOW,
                NOW);

        when(userRepository.findById("lib-1")).thenReturn(Optional.of(librarian));
        when(userRepository.findById("stu-1")).thenReturn(Optional.of(activeStudent));
        when(bookRepository.findById("book-1")).thenReturn(Optional.of(availableBook));
    }

    @Test
    void issuesLoanSuccessfullyAndDecrementsStock() {
        when(loanRepository.countByStudentIdAndStatus("stu-1", LoanStatus.ACTIVE)).thenReturn(0L);
        when(loanRepository.existsByStudentIdAndBookIdAndStatus("stu-1", "book-1", LoanStatus.ACTIVE))
                .thenReturn(false);
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(Book.class)))
                .thenReturn(UpdateResult.acknowledged(1L, 1L, null));
        when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));
        when(loanRepository.countByBookIdAndStatus("book-1", LoanStatus.ACTIVE)).thenReturn(1L);
        Book updatedBook = new Book(
                "book-1",
                "Effective Java",
                "Joshua Bloch",
                "9780134685991",
                "Programming",
                List.of("java"),
                "Essential Java patterns.",
                null,
                new ShelfLocation("1", "PR-01", "A"),
                3,
                2,
                false,
                NOW,
                NOW);
        when(bookRepository.findById("book-1"))
                .thenReturn(Optional.of(availableBook), Optional.of(updatedBook));

        LoanResponse response = coordinator.issueBook("lib-1", new IssueLoanRequest("stu-1", "book-1"));

        assertEquals(LoanStatus.ACTIVE, response.status());
        assertEquals(LocalDate.of(2026, 12, 16), response.issueDate());
        assertEquals(LocalDate.of(2026, 12, 30), response.dueDate());
        assertEquals(0L, response.finePaise());
        verify(loanRepository).save(any(Loan.class));
    }

    @Test
    void rejectsZeroStockInactiveStudentLimitAndDuplicateLoan() {
        Book emptyBook = new Book(
                "book-empty",
                "Out of Stock",
                "Author",
                null,
                "Science",
                List.of(),
                "No copies left.",
                null,
                new ShelfLocation("2", "SC-01", "A"),
                2,
                0,
                false,
                NOW,
                NOW);
        when(bookRepository.findById("book-empty")).thenReturn(Optional.of(emptyBook));
        ConflictException unavailable = assertThrows(
                ConflictException.class,
                () -> coordinator.issueBook("lib-1", new IssueLoanRequest("stu-1", "book-empty")));
        assertEquals("BOOK_UNAVAILABLE", unavailable.getCode());

        User inactive = new User(
                "stu-off",
                "off@example.test",
                "Inactive",
                "hash",
                com.libra.model.Role.STUDENT,
                false,
                "CS",
                "STU-99",
                List.of(),
                12,
                NOW);
        when(userRepository.findById("stu-off")).thenReturn(Optional.of(inactive));
        ConflictException inactiveErr = assertThrows(
                ConflictException.class,
                () -> coordinator.issueBook("lib-1", new IssueLoanRequest("stu-off", "book-1")));
        assertEquals("MEMBER_INACTIVE", inactiveErr.getCode());

        when(loanRepository.countByStudentIdAndStatus("stu-1", LoanStatus.ACTIVE)).thenReturn(3L);
        ConflictException limitErr = assertThrows(
                ConflictException.class,
                () -> coordinator.issueBook("lib-1", new IssueLoanRequest("stu-1", "book-1")));
        assertEquals("LOAN_LIMIT_REACHED", limitErr.getCode());

        when(loanRepository.countByStudentIdAndStatus("stu-1", LoanStatus.ACTIVE)).thenReturn(1L);
        when(loanRepository.existsByStudentIdAndBookIdAndStatus("stu-1", "book-1", LoanStatus.ACTIVE))
                .thenReturn(true);
        ConflictException dupErr = assertThrows(
                ConflictException.class,
                () -> coordinator.issueBook("lib-1", new IssueLoanRequest("stu-1", "book-1")));
        assertEquals("DUPLICATE_ACTIVE_LOAN", dupErr.getCode());
    }

    @Test
    void returnsOverdueLoanComputesFineRejectsDuplicateReturnAndSettlesFine() {
        Book loanedBook = new Book(
                "book-1",
                "Effective Java",
                "Joshua Bloch",
                "9780134685991",
                "Programming",
                List.of("java"),
                "Essential Java patterns.",
                null,
                new ShelfLocation("1", "PR-01", "A"),
                3,
                2,
                false,
                NOW,
                NOW);
        Book restoredBook = new Book(
                "book-1",
                "Effective Java",
                "Joshua Bloch",
                "9780134685991",
                "Programming",
                List.of("java"),
                "Essential Java patterns.",
                null,
                new ShelfLocation("1", "PR-01", "A"),
                3,
                3,
                false,
                NOW,
                NOW);
        Loan overdueLoan = Loan.issue(
                "loan-1",
                "stu-1",
                "book-1",
                LocalDate.of(2026, 11, 29),
                LocalDate.of(2026, 12, 13),
                "lib-1",
                NOW.minusSeconds(86400L * 17));
        when(loanRepository.findById("loan-1")).thenReturn(Optional.of(overdueLoan));
        when(bookRepository.findById("book-1"))
                .thenReturn(Optional.of(loanedBook), Optional.of(restoredBook));
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(Loan.class)))
                .thenReturn(UpdateResult.acknowledged(1L, 1L, null));
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(Book.class)))
                .thenReturn(UpdateResult.acknowledged(1L, 1L, null));
        when(loanRepository.countByBookIdAndStatus("book-1", LoanStatus.ACTIVE)).thenReturn(0L);

        // Today is 2026-12-16 -> 3 overdue days * 500 paise = 1500 paise
        LoanResponse returned = coordinator.returnBook("lib-1", "loan-1");
        assertEquals(LoanStatus.RETURNED, returned.status());
        assertEquals(1500L, returned.finePaise());
        assertFalse(returned.fineSettled());

        // Duplicate return fails with LOAN_ALREADY_RETURNED without modifying inventory
        ConflictException doubleReturn = assertThrows(
                ConflictException.class, () -> coordinator.returnBook("lib-1", "loan-1"));
        assertEquals("LOAN_ALREADY_RETURNED", doubleReturn.getCode());

        // Settle fine
        LoanResponse settled = coordinator.settleFine("lib-1", "loan-1");
        assertTrue(settled.fineSettled());
        assertEquals(1500L, settled.finePaise());
    }

    @Test
    void translatesTransientTransactionFailureCleanlyWithoutSavingLoan() {
        when(loanRepository.countByStudentIdAndStatus("stu-1", LoanStatus.ACTIVE)).thenReturn(0L);
        when(loanRepository.existsByStudentIdAndBookIdAndStatus("stu-1", "book-1", LoanStatus.ACTIVE))
                .thenReturn(false);
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(Book.class)))
                .thenThrow(new CannotAcquireLockException("WriteConflict"));

        ConflictException txErr = assertThrows(
                ConflictException.class,
                () -> coordinator.issueBook("lib-1", new IssueLoanRequest("stu-1", "book-1")));
        assertEquals("TRANSACTION_CONFLICT", txErr.getCode());
        verify(loanRepository, never()).save(any());
    }
}
