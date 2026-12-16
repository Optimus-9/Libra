package com.libra.service;

import com.libra.dto.BookResponse;
import com.libra.dto.IssueLoanRequest;
import com.libra.dto.LoanResponse;
import com.libra.dto.ReservationResponse;
import com.libra.exception.ConflictException;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.stereotype.Service;

/**
 * Serializes inventory-changing, circulation-changing, and reservation-changing mutations using a
 * single shared JVM lock held across each transactional boundary.
 */
@Service
public class CirculationCoordinator {

    private final ReentrantLock mutationLock = new ReentrantLock(true);
    private final LoanTransactionService loanTransactionService;
    private final ReservationTransactionService reservationTransactionService;
    private final ReservationAllocationSupport allocationSupport;

    public CirculationCoordinator(
            LoanTransactionService loanTransactionService,
            ReservationTransactionService reservationTransactionService,
            ReservationAllocationSupport allocationSupport) {
        this.loanTransactionService = loanTransactionService;
        this.reservationTransactionService = reservationTransactionService;
        this.allocationSupport = allocationSupport;
    }

    public LoanResponse issueBook(String librarianId, IssueLoanRequest request) {
        return executeLocked(() -> loanTransactionService.issueBook(librarianId, request));
    }

    public LoanResponse returnBook(String librarianId, String loanId) {
        return executeLocked(() -> loanTransactionService.returnBook(librarianId, loanId));
    }

    public LoanResponse renewLoan(String librarianId, String loanId) {
        return executeLocked(() -> loanTransactionService.renewLoan(librarianId, loanId));
    }

    public LoanResponse settleFine(String librarianId, String loanId) {
        return executeLocked(() -> loanTransactionService.settleFine(librarianId, loanId));
    }

    public BookResponse adjustBookStock(String bookId, int totalCopies) {
        return executeLocked(() -> loanTransactionService.adjustBookStock(bookId, totalCopies));
    }

    public void archiveBook(String bookId) {
        executeLocked(() -> {
            loanTransactionService.archiveBook(bookId);
            return null;
        });
    }

    public ReservationResponse createReservation(String studentId, String bookId) {
        return executeLocked(
                () -> reservationTransactionService.createReservation(studentId, bookId));
    }

    public void cancelReservation(String studentId, String reservationId) {
        executeLocked(() -> {
            reservationTransactionService.cancelReservation(studentId, reservationId);
            return null;
        });
    }

    public void reconcileExpiredReservationsIfAny() {
        if (allocationSupport != null && allocationSupport.hasExpiredReadyReservations()) {
            executeLocked(() -> {
                reservationTransactionService.processExpiredReservations();
                return null;
            });
        }
    }

    private <T> T executeLocked(Supplier<T> work) {
        mutationLock.lock();
        try {
            return work.get();
        } catch (TransientDataAccessException ex) {
            throw new ConflictException(
                    "TRANSACTION_CONFLICT",
                    "Concurrent transaction conflict detected. Please retry the operation.");
        } finally {
            mutationLock.unlock();
        }
    }
}
