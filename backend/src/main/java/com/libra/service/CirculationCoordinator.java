package com.libra.service;

import com.libra.dto.BookResponse;
import com.libra.dto.IssueLoanRequest;
import com.libra.dto.LoanResponse;
import com.libra.exception.ConflictException;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.stereotype.Service;

/**
 * Serializes inventory-changing and circulation-changing mutations using a single shared JVM lock
 * held across each transactional boundary in {@link LoanTransactionService}.
 */
@Service
public class CirculationCoordinator {

    private final ReentrantLock mutationLock = new ReentrantLock(true);
    private final LoanTransactionService loanTransactionService;

    public CirculationCoordinator(LoanTransactionService loanTransactionService) {
        this.loanTransactionService = loanTransactionService;
    }

    public LoanResponse issueBook(String librarianId, IssueLoanRequest request) {
        return executeLocked(() -> loanTransactionService.issueBook(librarianId, request));
    }

    public LoanResponse returnBook(String librarianId, String loanId) {
        return executeLocked(() -> loanTransactionService.returnBook(librarianId, loanId));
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
