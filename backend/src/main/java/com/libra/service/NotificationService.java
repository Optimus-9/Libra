package com.libra.service;

import com.libra.dto.NotificationResponse;
import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import com.libra.model.NotificationType;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.ReservationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Derives student-specific in-app alerts directly from persisted loan and reservation state.
 * Never persists notification records or dispatches external messages.
 */
@Service
public class NotificationService {

    private final LoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final BookRepository bookRepository;
    private final FineCalculator fineCalculator;
    private final CirculationCoordinator circulationCoordinator;
    private final Clock clock;

    public NotificationService(
            LoanRepository loanRepository,
            ReservationRepository reservationRepository,
            BookRepository bookRepository,
            FineCalculator fineCalculator,
            CirculationCoordinator circulationCoordinator,
            Clock clock) {
        this.loanRepository = loanRepository;
        this.reservationRepository = reservationRepository;
        this.bookRepository = bookRepository;
        this.fineCalculator = fineCalculator;
        this.circulationCoordinator = circulationCoordinator;
        this.clock = clock;
    }

    public List<NotificationResponse> getNotificationsForStudent(String studentId) {
        circulationCoordinator.reconcileExpiredReservationsIfAny();

        Instant now = Instant.now(clock);
        LocalDate today = fineCalculator.today();

        List<Loan> activeLoans = loanRepository
                .findByStudentIdAndStatusOrderByIssueDateDescCreatedAtDesc(
                        studentId, LoanStatus.ACTIVE);
        List<Reservation> ownReservations =
                reservationRepository.findByStudentIdOrderByCreatedAtDescIdDesc(studentId);

        if (activeLoans.isEmpty() && ownReservations.isEmpty()) {
            return List.of();
        }

        Map<String, Book> booksById = bookRepository.findAll().stream()
                .collect(Collectors.toMap(Book::getId, Function.identity(), (a, b) -> a));

        List<NotificationResponse> alerts = new ArrayList<>();

        for (Loan loan : activeLoans) {
            Book book = booksById.get(loan.getBookId());
            String bookTitle = book != null ? book.getTitle() : "Library Volume";

            if (loan.isOverdueOn(today)) {
                long overdueDays = fineCalculator.calculateOverdueDays(loan.getDueDate(), today);
                long finePaise = fineCalculator.calculateFinePaise(loan.getDueDate(), today);
                alerts.add(new NotificationResponse(
                        "overdue:" + loan.getId(),
                        NotificationType.OVERDUE,
                        "Overdue loan: " + bookTitle,
                        "Was due on "
                                + loan.getDueDate()
                                + " ("
                                + overdueDays
                                + (overdueDays == 1 ? " day overdue, accrued fine ₹" : " days overdue, accrued fine ₹")
                                + formatRupees(finePaise)
                                + "). Return promptly to stop fine accrual.",
                        loan.getId(),
                        loan.getBookId(),
                        bookTitle,
                        loan.getDueDate(),
                        loan.getDueDate().atStartOfDay(FineCalculator.LIBRARY_ZONE).toInstant(),
                        "/app/my-loans"));
            } else if (loan.isDueSoonOn(today, FineCalculator.DUE_SOON_WINDOW_DAYS)) {
                long daysRemaining = Math.max(0L, ChronoUnit.DAYS.between(today, loan.getDueDate()));
                String timing = daysRemaining == 0L
                        ? "Due today (" + loan.getDueDate() + ")."
                        : daysRemaining == 1L
                                ? "Due tomorrow (" + loan.getDueDate() + ")."
                                : "Due in " + daysRemaining + " days (" + loan.getDueDate() + ").";
                alerts.add(new NotificationResponse(
                        "due:" + loan.getId(),
                        NotificationType.DUE_SOON,
                        "Return due soon: " + bookTitle,
                        timing + " Return on time or check eligibility for renewal at the desk.",
                        loan.getId(),
                        loan.getBookId(),
                        bookTitle,
                        loan.getDueDate(),
                        loan.getDueDate().atStartOfDay(FineCalculator.LIBRARY_ZONE).toInstant(),
                        "/app/my-loans"));
            }
        }

        for (Reservation res : ownReservations) {
            if (res.getStatus() == ReservationStatus.READY && !res.isExpiredAt(now)) {
                Book book = booksById.get(res.getBookId());
                String bookTitle = book != null ? book.getTitle() : "Reserved Volume";
                LocalDate pickupDate = res.getReadyUntil()
                        .atZone(FineCalculator.LIBRARY_ZONE)
                        .toLocalDate();
                alerts.add(new NotificationResponse(
                        "ready:" + res.getId(),
                        NotificationType.RESERVATION_READY,
                        "Reservation ready: " + bookTitle,
                        "A returned copy is held at the circulation desk. Collect before the 48-hour hold expires on "
                                + pickupDate
                                + ".",
                        res.getId(),
                        res.getBookId(),
                        bookTitle,
                        pickupDate,
                        res.getReadyUntil(),
                        "/app/my-reservations"));
            }
        }

        return alerts.stream()
                .sorted(Comparator
                        .comparingInt((NotificationResponse n) -> severityRank(n.type()))
                        .thenComparing(
                                NotificationResponse::timestamp,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(NotificationResponse::id))
                .toList();
    }

    private static int severityRank(NotificationType type) {
        return switch (type) {
            case OVERDUE -> 0;
            case RESERVATION_READY -> 1;
            case DUE_SOON -> 2;
        };
    }

    private static String formatRupees(long paise) {
        if (paise % 100L == 0L) {
            return Long.toString(paise / 100L);
        }
        return String.format("%.2f", paise / 100.0d);
    }
}
