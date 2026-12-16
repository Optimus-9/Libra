package com.libra.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.libra.dto.CirculationSummaryResponse;
import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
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
import org.junit.jupiter.api.Test;

class LoanQueryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-17T06:00:00Z");

    @Test
    void circulationSummaryReconcilesExpiredHoldsAndExcludesReadyHoldsFromBorrowedCopies() {
        LoanRepository loanRepository = mock(LoanRepository.class);
        BookRepository bookRepository = mock(BookRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        ReservationRepository reservationRepository = mock(ReservationRepository.class);
        CirculationCoordinator circulationCoordinator = mock(CirculationCoordinator.class);
        FineCalculator fineCalculator = new FineCalculator(Clock.fixed(NOW, ZoneId.of("Asia/Kolkata")));
        LoanQueryService loanQueryService = new LoanQueryService(
                loanRepository,
                bookRepository,
                userRepository,
                reservationRepository,
                circulationCoordinator,
                fineCalculator,
                new LoanMapper(fineCalculator));

        Book activeBook = new Book(
                "book-1",
                "Designing Data-Intensive Applications",
                "Martin Kleppmann",
                null,
                "Systems",
                List.of(),
                "Distributed data systems.",
                null,
                new ShelfLocation("1", "R-02", "B"),
                3,
                1,
                false,
                NOW,
                NOW);
        Book archivedBook = new Book(
                "book-arch",
                "Legacy Manual",
                "Author",
                null,
                "Archive",
                List.of(),
                "Archived manual.",
                null,
                new ShelfLocation("2", "R-09", "C"),
                2,
                0,
                true,
                NOW,
                NOW);
        Loan activeLoan = Loan.issue(
                "loan-1",
                "stu-1",
                "book-1",
                LocalDate.of(2026, 12, 16),
                LocalDate.of(2026, 12, 30),
                "lib-1",
                NOW);
        Reservation readyActive = new Reservation(
                "res-1", "stu-2", "book-1", ReservationStatus.READY, NOW, NOW.plusSeconds(3600), NOW);
        Reservation readyArchived = new Reservation(
                "res-2", "stu-1", "book-arch", ReservationStatus.READY, NOW, NOW.plusSeconds(3600), NOW);
        User activeStudent = User.createStudent(
                "stu-1", "s1@example.test", "Ananya", "hash", "CS", "S-1", List.of(), NOW);

        when(loanRepository.findAll()).thenReturn(List.of(activeLoan));
        when(bookRepository.findAll()).thenReturn(List.of(activeBook, archivedBook));
        when(userRepository.findAll()).thenReturn(List.of(activeStudent));
        when(reservationRepository.findByStatus(ReservationStatus.READY))
                .thenReturn(List.of(readyActive, readyArchived));

        CirculationSummaryResponse summary = loanQueryService.getCirculationSummary();

        verify(circulationCoordinator).reconcileExpiredReservationsIfAny();
        assertEquals(1L, summary.activeTitles());
        assertEquals(3L, summary.totalCopies());
        assertEquals(1L, summary.availableCopies());
        assertEquals(1L, summary.borrowedCopies());
        assertEquals(1L, summary.activeLoans());
        assertEquals(1L, summary.activeStudents());
    }
}
