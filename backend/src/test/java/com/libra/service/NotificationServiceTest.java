package com.libra.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.libra.dto.NotificationResponse;
import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.NotificationType;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import com.libra.model.ShelfLocation;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.ReservationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NotificationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T08:00:00Z"); // 2026-12-16 IST
    private static final ZoneId KOLKATA = ZoneId.of("Asia/Kolkata");

    private LoanRepository loanRepository;
    private ReservationRepository reservationRepository;
    private BookRepository bookRepository;
    private CirculationCoordinator coordinator;
    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        loanRepository = mock(LoanRepository.class);
        reservationRepository = mock(ReservationRepository.class);
        bookRepository = mock(BookRepository.class);
        coordinator = mock(CirculationCoordinator.class);
        Clock fixedClock = Clock.fixed(NOW, KOLKATA);
        FineCalculator fineCalculator = new FineCalculator(fixedClock);
        notificationService = new NotificationService(
                loanRepository,
                reservationRepository,
                bookRepository,
                fineCalculator,
                coordinator,
                fixedClock);
    }

    @Test
    void derivesStableMutuallyExclusiveAlertsAndExcludesExpiredOrSafeLoans() {
        Loan overdueLoan = Loan.issue(
                "l-over",
                "stu-1",
                "b-1",
                LocalDate.of(2026, 11, 29),
                LocalDate.of(2026, 12, 13),
                "lib-1",
                NOW.minusSeconds(86400 * 17));
        Loan dueSoonLoan = Loan.issue(
                "l-due",
                "stu-1",
                "b-2",
                LocalDate.of(2026, 12, 4),
                LocalDate.of(2026, 12, 18),
                "lib-1",
                NOW.minusSeconds(86400 * 12));
        Loan safeLoan = Loan.issue(
                "l-safe",
                "stu-1",
                "b-3",
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 28),
                "lib-1",
                NOW.minusSeconds(86400 * 2));

        Reservation readyValid = new Reservation(
                "r-ready",
                "stu-1",
                "b-4",
                ReservationStatus.READY,
                NOW.minusSeconds(7200),
                NOW.plusSeconds(36000),
                NOW.minusSeconds(3600));
        Reservation readyExpired = new Reservation(
                "r-exp",
                "stu-1",
                "b-5",
                ReservationStatus.READY,
                NOW.minusSeconds(Reservation.PICKUP_WINDOW_HOURS * 3600 + 500),
                NOW.minusSeconds(60),
                NOW.minusSeconds(3600));
        Reservation waitingOnly = Reservation.createWaiting("r-wait", "stu-1", "b-5", NOW);

        when(loanRepository.findByStudentIdAndStatusOrderByIssueDateDescCreatedAtDesc(
                "stu-1", com.libra.model.LoanStatus.ACTIVE))
                .thenReturn(List.of(overdueLoan, dueSoonLoan, safeLoan));
        when(reservationRepository.findByStudentIdOrderByCreatedAtDescIdDesc("stu-1"))
                .thenReturn(List.of(readyValid, readyExpired, waitingOnly));
        when(bookRepository.findAll()).thenReturn(List.of(
                book("b-1", "Operating System Concepts"),
                book("b-2", "Introduction to Algorithms"),
                book("b-3", "Clean Code"),
                book("b-4", "SICP"),
                book("b-5", "Refactoring")));

        List<NotificationResponse> alerts = notificationService.getNotificationsForStudent("stu-1");
        verify(coordinator).reconcileExpiredReservationsIfAny();

        // Only 3 alerts: overdue (never also due:), valid ready, due-soon
        assertEquals(3, alerts.size());

        assertEquals("overdue:l-over", alerts.get(0).id());
        assertEquals(NotificationType.OVERDUE, alerts.get(0).type());
        assertTrue(alerts.get(0).message().contains("3 days overdue"));
        assertTrue(alerts.get(0).message().contains("₹15"));

        assertEquals("ready:r-ready", alerts.get(1).id());
        assertEquals(NotificationType.RESERVATION_READY, alerts.get(1).type());

        assertEquals("due:l-due", alerts.get(2).id());
        assertEquals(NotificationType.DUE_SOON, alerts.get(2).type());

        // Overdue loan never produces a duplicate due: alert
        assertFalse(alerts.stream().anyMatch(a -> a.id().equals("due:l-over")));
        assertFalse(alerts.stream().anyMatch(a -> a.id().equals("ready:r-exp")));
    }

    private static Book book(String id, String title) {
        return new Book(
                id,
                title,
                "Author",
                null,
                "Computer Science",
                List.of("cs"),
                "Book description for " + title,
                null,
                new ShelfLocation("1", "R-1", "A"),
                2,
                1,
                false,
                NOW,
                NOW);
    }
}
