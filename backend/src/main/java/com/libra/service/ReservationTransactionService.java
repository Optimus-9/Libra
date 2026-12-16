package com.libra.service;

import com.libra.dto.ReservationResponse;
import com.libra.exception.ConflictException;
import com.libra.exception.ForbiddenException;
import com.libra.exception.ResourceNotFoundException;
import com.libra.model.Book;
import com.libra.model.LibraryMember;
import com.libra.model.LoanStatus;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import com.libra.model.Student;
import com.libra.model.User;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.ReservationRepository;
import com.libra.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Executes atomic MongoDB transactions for student reservations, cancellations, and expired-hold
 * cleanup/reallocation. Must be invoked exclusively via {@link CirculationCoordinator}.
 */
@Service
public class ReservationTransactionService {

    private static final List<ReservationStatus> ACTIVE_STATUSES =
            List.of(ReservationStatus.WAITING, ReservationStatus.READY);

    private final ReservationRepository reservationRepository;
    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final LoanRepository loanRepository;
    private final ReservationAllocationSupport allocationSupport;
    private final ReservationMapper reservationMapper;
    private final Clock clock;

    public ReservationTransactionService(
            ReservationRepository reservationRepository,
            BookRepository bookRepository,
            UserRepository userRepository,
            LoanRepository loanRepository,
            ReservationAllocationSupport allocationSupport,
            ReservationMapper reservationMapper,
            Clock clock) {
        this.reservationRepository = reservationRepository;
        this.bookRepository = bookRepository;
        this.userRepository = userRepository;
        this.loanRepository = loanRepository;
        this.allocationSupport = allocationSupport;
        this.reservationMapper = reservationMapper;
        this.clock = clock;
    }

    @Transactional
    public ReservationResponse createReservation(String studentId, String rawBookId) {
        User studentUser = userRepository
                .findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student account not found."));
        LibraryMember member = studentUser.toDomainMember();
        if (!(member instanceof Student student) || !student.canBorrow()) {
            throw new ConflictException(
                    "MEMBER_INACTIVE", "Only active student accounts may place reservations.");
        }

        String bookId = rawBookId.trim();
        Instant now = Instant.now(clock);

        Book existingBook = bookRepository
                .findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        if (existingBook.isArchived()) {
            throw new ConflictException("BOOK_ARCHIVED", "Archived books cannot be reserved.");
        }

        if (loanRepository.existsByStudentIdAndBookIdAndStatus(studentId, bookId, LoanStatus.ACTIVE)) {
            throw new ConflictException(
                    "RESERVATION_CONFLICT",
                    "You already have this title checked out on an active loan.");
        }

        if (reservationRepository.existsByStudentIdAndBookIdAndStatusIn(
                studentId, bookId, ACTIVE_STATUSES)) {
            throw new ConflictException(
                    "RESERVATION_CONFLICT",
                    "You already hold an active reservation for this title.");
        }

        allocationSupport.reconcileBookQueue(bookId, now);

        Book refreshedBook = bookRepository
                .findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        if (refreshedBook.getAvailableCopies() > 0) {
            throw new ConflictException(
                    "RESERVATION_CONFLICT",
                    "Copies are currently available on shelf; please borrow directly from the library desk.");
        }

        Reservation reservation = Reservation.createWaiting(
                "res-" + UUID.randomUUID(), studentId, bookId, now);
        Reservation saved = reservationRepository.save(reservation);
        allocationSupport.verifyBookInvariant(bookId);
        return reservationMapper.toResponse(saved, studentUser, refreshedBook);
    }

    @Transactional
    public void cancelReservation(String studentId, String reservationId) {
        Reservation reservation = reservationRepository
                .findById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation record not found."));

        if (!reservation.getStudentId().equals(studentId)) {
            throw new ForbiddenException("You can only cancel your own reservations.");
        }

        Instant now = Instant.now(clock);
        String bookId = reservation.getBookId();
        boolean wasReady = reservation.getStatus() == ReservationStatus.READY;
        if (wasReady && reservation.isExpiredAt(now)) {
            allocationSupport.reconcileBookQueue(bookId, now);
            allocationSupport.verifyBookInvariant(bookId);
            throw new ConflictException(
                    "RESERVATION_CONFLICT",
                    "This pickup reservation has already expired.");
        }

        ReservationStatus priorStatus = reservation.getStatus();
        reservation.cancel(now);
        allocationSupport.updateReservationStatusConditionally(
                reservation.getId(), priorStatus, ReservationStatus.CANCELLED, null, now);

        if (wasReady) {
            Book book = bookRepository
                    .findById(bookId)
                    .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
            allocationSupport.allocateReturnedCopy(book, now);
        }

        allocationSupport.reconcileBookQueue(bookId, now);
        allocationSupport.verifyBookInvariant(bookId);
    }

    @Transactional
    public int processExpiredReservations() {
        Instant now = Instant.now(clock);
        Set<String> affectedBooks = allocationSupport.findBooksWithExpiredReadyHolds(now);
        for (String bookId : affectedBooks) {
            allocationSupport.reconcileBookQueue(bookId, now);
            allocationSupport.verifyBookInvariant(bookId);
        }
        return affectedBooks.size();
    }
}
