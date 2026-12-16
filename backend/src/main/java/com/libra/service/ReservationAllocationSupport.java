package com.libra.service;

import com.libra.exception.ConflictException;
import com.libra.exception.ResourceNotFoundException;
import com.libra.model.Book;
import com.libra.model.LoanStatus;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.ReservationRepository;
import com.libra.repository.UserRepository;
import com.mongodb.client.result.UpdateResult;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Shared FIFO reservation expiration and queue allocation rules invoked inside active
 * transactions coordinated by {@link CirculationCoordinator}.
 */
@Component
public class ReservationAllocationSupport {

    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final LoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final MongoTemplate mongoTemplate;
    private final Clock clock;

    public ReservationAllocationSupport(
            BookRepository bookRepository,
            UserRepository userRepository,
            LoanRepository loanRepository,
            ReservationRepository reservationRepository,
            MongoTemplate mongoTemplate,
            Clock clock) {
        this.bookRepository = bookRepository;
        this.userRepository = userRepository;
        this.loanRepository = loanRepository;
        this.reservationRepository = reservationRepository;
        this.mongoTemplate = mongoTemplate;
        this.clock = clock;
    }

    public boolean hasExpiredReadyReservations() {
        Instant now = Instant.now(clock);
        return reservationRepository.findByStatus(ReservationStatus.READY).stream()
                .anyMatch(res -> res.isExpiredAt(now));
    }

    public Set<String> findBooksWithExpiredReadyHolds(Instant now) {
        Set<String> bookIds = new HashSet<>();
        for (Reservation ready : reservationRepository.findByStatus(ReservationStatus.READY)) {
            if (ready.isExpiredAt(now)) {
                bookIds.add(ready.getBookId());
            }
        }
        return bookIds;
    }

    /**
     * Expires elapsed READY holds and promotes FIFO WAITING entries up to freed + available copies
     * within the caller's active MongoDB transaction.
     */
    public Book reconcileBookQueue(String bookId, Instant now) {
        Book book = bookRepository
                .findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        return reconcileBookQueue(book, now);
    }

    /**
     * Reconciles expired READY holds and allocates free copies for an already loaded {@link Book}.
     */
    public Book reconcileBookQueue(Book book, Instant now) {
        String bookId = book.getId();
        List<Reservation> readyList = reservationRepository
                .findByBookIdAndStatusOrderByCreatedAtAscIdAsc(bookId, ReservationStatus.READY);

        int releasedHoldSlots = 0;
        for (Reservation ready : readyList) {
            if (ready.isExpiredAt(now)) {
                ready.expire(now);
                updateReservationStatusConditionally(
                        ready.getId(), ReservationStatus.READY, ReservationStatus.EXPIRED, null, now);
                releasedHoldSlots++;
            }
        }

        int newlyReadyCount = 0;
        int availablePool = book.isArchived()
                ? 0
                : Math.max(0, book.getAvailableCopies() + releasedHoldSlots);

        if (availablePool > 0) {
            List<Reservation> waitingQueue = reservationRepository
                    .findByBookIdAndStatusOrderByCreatedAtAscIdAsc(bookId, ReservationStatus.WAITING);
            Instant pickupDeadline = now.plus(Reservation.PICKUP_WINDOW);
            for (Reservation waiting : waitingQueue) {
                if (newlyReadyCount >= availablePool) {
                    break;
                }
                if (!isEligibleToHold(waiting.getStudentId(), bookId)) {
                    continue;
                }
                waiting.markReady(pickupDeadline, now);
                updateReservationStatusConditionally(
                        waiting.getId(),
                        ReservationStatus.WAITING,
                        ReservationStatus.READY,
                        pickupDeadline,
                        now);
                newlyReadyCount++;
            }
        }

        int netAvailableDelta = releasedHoldSlots - newlyReadyCount;
        if (netAvailableDelta != 0) {
            applyAvailableStockDelta(bookId, book.getTotalCopies(), netAvailableDelta, now);
            return bookRepository
                    .findById(bookId)
                    .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        }
        return book;
    }

    /**
     * Assigns one returned copy directly to the oldest eligible WAITING student, or restores
     * one free copy to inventory when no eligible WAITING entry exists.
     */
    public boolean allocateReturnedCopy(Book book, Instant now) {
        if (!book.isArchived()) {
            List<Reservation> waitingQueue = reservationRepository
                    .findByBookIdAndStatusOrderByCreatedAtAscIdAsc(
                            book.getId(), ReservationStatus.WAITING);
            Instant pickupDeadline = now.plus(Reservation.PICKUP_WINDOW);
            for (Reservation waiting : waitingQueue) {
                if (!isEligibleToHold(waiting.getStudentId(), book.getId())) {
                    continue;
                }
                waiting.markReady(pickupDeadline, now);
                updateReservationStatusConditionally(
                        waiting.getId(),
                        ReservationStatus.WAITING,
                        ReservationStatus.READY,
                        pickupDeadline,
                        now);
                return true;
            }
        }

        book.checkinCopy(now);
        applyAvailableStockDelta(book.getId(), book.getTotalCopies(), 1, now);
        return false;
    }

    public boolean isEligibleToHold(String studentId, String bookId) {
        User user = userRepository.findById(studentId).orElse(null);
        if (user == null || !user.isActive() || user.getRole() != Role.STUDENT) {
            return false;
        }
        return !loanRepository.existsByStudentIdAndBookIdAndStatus(
                studentId, bookId, LoanStatus.ACTIVE);
    }

    public void updateReservationStatusConditionally(
            String reservationId,
            ReservationStatus expectedStatus,
            ReservationStatus nextStatus,
            Instant readyUntil,
            Instant updatedAt) {
        Update update = new Update()
                .set("status", nextStatus)
                .set("updatedAt", updatedAt);
        if (readyUntil != null) {
            update.set("readyUntil", readyUntil);
        }
        UpdateResult result = mongoTemplate.updateFirst(
                Query.query(
                        Criteria.where("_id").is(reservationId).and("status").is(expectedStatus)),
                update,
                Reservation.class);
        if (result.getModifiedCount() != 1) {
            throw new ConflictException(
                    "RESERVATION_CONFLICT",
                    "Reservation state changed before transition could complete. Please retry.");
        }
    }

    public void applyAvailableStockDelta(String bookId, int totalCopies, int delta, Instant now) {
        if (delta == 0) {
            return;
        }
        Criteria criteria = Criteria.where("_id").is(bookId);
        if (delta > 0) {
            criteria = criteria.and("availableCopies").lte(totalCopies - delta);
        } else {
            criteria = criteria.and("availableCopies").gte(-delta);
        }
        UpdateResult result = mongoTemplate.updateFirst(
                Query.query(criteria),
                new Update().inc("availableCopies", delta).set("updatedAt", now),
                Book.class);
        if (result.getModifiedCount() != 1) {
            throw new ConflictException(
                    "STOCK_CONFLICT",
                    "Book inventory invariant changed before queue allocation could complete.");
        }
    }

    public void verifyBookInvariant(String bookId) {
        Book refreshed = bookRepository
                .findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        long activeLoans = loanRepository.countByBookIdAndStatus(bookId, LoanStatus.ACTIVE);
        long readyHolds = reservationRepository.countByBookIdAndStatus(bookId, ReservationStatus.READY);
        if (refreshed.getAvailableCopies() < 0
                || refreshed.getTotalCopies() < 0
                || refreshed.getAvailableCopies() + activeLoans + readyHolds != refreshed.getTotalCopies()) {
            throw new ConflictException(
                    "STOCK_CONFLICT",
                    "Book inventory invariant mismatch detected for title " + bookId + ".");
        }
    }
}
