package com.libra.service;

import com.libra.dto.BookResponse;
import com.libra.dto.IssueLoanRequest;
import com.libra.dto.LoanResponse;
import com.libra.exception.ConflictException;
import com.libra.exception.ResourceNotFoundException;
import com.libra.exception.ValidationException;
import com.libra.model.Book;
import com.libra.model.LibraryMember;
import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import com.libra.model.Student;
import com.libra.model.User;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.ReservationRepository;
import com.libra.repository.UserRepository;
import com.mongodb.client.result.UpdateResult;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Executes atomic multi-document circulation, fine settlement, and stock mutations inside
 * MongoDB transactions. Callers must invoke via {@link CirculationCoordinator}.
 */
@Service
public class LoanTransactionService {

    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final LoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final ReservationAllocationSupport allocationSupport;
    private final MongoTemplate mongoTemplate;
    private final FineCalculator fineCalculator;
    private final LoanMapper loanMapper;
    private final Clock clock;

    public LoanTransactionService(
            BookRepository bookRepository,
            UserRepository userRepository,
            LoanRepository loanRepository,
            ReservationRepository reservationRepository,
            ReservationAllocationSupport allocationSupport,
            MongoTemplate mongoTemplate,
            FineCalculator fineCalculator,
            LoanMapper loanMapper,
            Clock clock) {
        this.bookRepository = bookRepository;
        this.userRepository = userRepository;
        this.loanRepository = loanRepository;
        this.reservationRepository = reservationRepository;
        this.allocationSupport = allocationSupport;
        this.mongoTemplate = mongoTemplate;
        this.fineCalculator = fineCalculator;
        this.loanMapper = loanMapper;
        this.clock = clock;
    }

    @Transactional
    public LoanResponse issueBook(String librarianId, IssueLoanRequest request) {
        User librarianUser = requireActiveLibrarian(librarianId);
        String studentId = request.studentId().trim();
        String bookId = request.bookId().trim();

        User studentUser = userRepository
                .findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student account not found."));
        LibraryMember member = studentUser.toDomainMember();
        if (!(member instanceof Student student)) {
            throw new ValidationException(
                    "Only student accounts may borrow books.",
                    Map.of("studentId", "Selected member is not a student."));
        }
        if (!student.canBorrow()) {
            throw new ConflictException(
                    "MEMBER_INACTIVE", "Student account is inactive and cannot borrow books.");
        }

        Book book = bookRepository
                .findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        if (book.isArchived()) {
            throw new ConflictException("BOOK_ARCHIVED", "Archived books cannot be issued.");
        }

        long activeStudentLoans = loanRepository.countByStudentIdAndStatus(studentId, LoanStatus.ACTIVE);
        if (!student.canBorrowMore((int) activeStudentLoans)) {
            throw new ConflictException(
                    "LOAN_LIMIT_REACHED",
                    "Student has reached the maximum of " + student.getMaxActiveLoans() + " active loans.");
        }

        if (loanRepository.existsByStudentIdAndBookIdAndStatus(studentId, bookId, LoanStatus.ACTIVE)) {
            throw new ConflictException(
                    "DUPLICATE_ACTIVE_LOAN",
                    "Student already holds an active loan for this title.");
        }

        Instant now = Instant.now(clock);
        Book currentBook = allocationSupport.reconcileBookQueue(book, now);
        Optional<Reservation> readyHold = reservationRepository.findByStudentIdAndBookIdAndStatus(
                studentId, bookId, ReservationStatus.READY);

        if (readyHold.isPresent()) {
            Reservation hold = readyHold.get();
            hold.markFulfilled(now);
            allocationSupport.updateReservationStatusConditionally(
                    hold.getId(),
                    ReservationStatus.READY,
                    ReservationStatus.FULFILLED,
                    null,
                    now);
        } else {
            if (currentBook.getAvailableCopies() <= 0) {
                throw new ConflictException(
                        "BOOK_UNAVAILABLE", "No unallocated copies are available for this title.");
            }
            currentBook.checkoutCopy(now);
            UpdateResult stockUpdate = mongoTemplate.updateFirst(
                    Query.query(
                            Criteria.where("_id").is(bookId)
                                    .and("archived").is(false)
                                    .and("availableCopies").gt(0)),
                    new Update()
                            .inc("availableCopies", -1)
                            .set("updatedAt", now),
                    Book.class);
            if (stockUpdate.getModifiedCount() != 1) {
                throw new ConflictException(
                        "STOCK_CONFLICT",
                        "Book availability changed before issuing could complete. Please retry.");
            }
        }

        LocalDate issueDate = fineCalculator.today();
        LocalDate dueDate = fineCalculator.defaultDueDate(issueDate);
        Loan loan = Loan.issue(
                "loan-" + UUID.randomUUID(),
                studentId,
                bookId,
                issueDate,
                dueDate,
                librarianUser.getId(),
                now);
        Loan savedLoan = loanRepository.save(loan);

        allocationSupport.verifyBookInvariant(bookId);
        return loanMapper.toResponse(savedLoan, studentUser, currentBook);
    }

    @Transactional
    public LoanResponse returnBook(String librarianId, String loanId) {
        User librarianUser = requireActiveLibrarian(librarianId);
        Loan loan = loanRepository
                .findById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan record not found."));

        if (loan.getStatus() != LoanStatus.ACTIVE) {
            throw new ConflictException(
                    "LOAN_ALREADY_RETURNED", "This loan has already been returned.");
        }

        Book book = bookRepository
                .findById(loan.getBookId())
                .orElseThrow(() -> new ResourceNotFoundException("Associated book not found."));
        User studentUser = userRepository.findById(loan.getStudentId()).orElse(null);

        Instant now = Instant.now(clock);
        LocalDate returnDate = fineCalculator.today();
        long finalFinePaise = fineCalculator.calculateFinePaise(loan.getDueDate(), returnDate);
        loan.markReturned(returnDate, finalFinePaise, librarianUser.getId());

        UpdateResult loanUpdate = mongoTemplate.updateFirst(
                Query.query(
                        Criteria.where("_id").is(loan.getId())
                                .and("status").is(LoanStatus.ACTIVE)),
                new Update()
                        .set("status", LoanStatus.RETURNED)
                        .set("returnDate", returnDate)
                        .set("finalFinePaise", finalFinePaise)
                        .set("fineSettled", finalFinePaise == 0L)
                        .set("returnedBy", librarianUser.getId()),
                Loan.class);
        if (loanUpdate.getModifiedCount() != 1) {
            throw new ConflictException(
                    "LOAN_ALREADY_RETURNED", "This loan has already been returned.");
        }

        Book currentBook = allocationSupport.reconcileBookQueue(book, now);
        allocationSupport.allocateReturnedCopy(currentBook, now);

        allocationSupport.verifyBookInvariant(currentBook.getId());
        return loanMapper.toResponse(loan, studentUser, currentBook);
    }

    @Transactional
    public LoanResponse settleFine(String librarianId, String loanId) {
        User librarianUser = requireActiveLibrarian(librarianId);
        Loan loan = loanRepository
                .findById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan record not found."));

        Instant now = Instant.now(clock);
        loan.settleFine(librarianUser.getId(), now);

        UpdateResult update = mongoTemplate.updateFirst(
                Query.query(
                        Criteria.where("_id").is(loanId)
                                .and("status").is(LoanStatus.RETURNED)
                                .and("fineSettled").is(false)
                                .and("finalFinePaise").gt(0)),
                new Update()
                        .set("fineSettled", true)
                        .set("fineSettledAt", now)
                        .set("fineSettledBy", librarianUser.getId()),
                Loan.class);
        if (update.getModifiedCount() != 1) {
            throw new ConflictException(
                    "FINE_ALREADY_SETTLED",
                    "Fine settlement could not be applied because the fine state changed.");
        }

        User studentUser = userRepository.findById(loan.getStudentId()).orElse(null);
        Book book = bookRepository.findById(loan.getBookId()).orElse(null);
        return loanMapper.toResponse(loan, studentUser, book);
    }

    @Transactional
    public LoanResponse renewLoan(String librarianId, String loanId) {
        requireActiveLibrarian(librarianId);
        Loan loan = loanRepository
                .findById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan record not found."));

        if (loan.getStatus() != LoanStatus.ACTIVE) {
            throw new ConflictException(
                    "LOAN_ALREADY_RETURNED", "Only active loans can be renewed.");
        }

        Instant now = Instant.now(clock);
        allocationSupport.reconcileBookQueue(loan.getBookId(), now);

        boolean reservedByAnotherStudent = reservationRepository
                .findByBookIdAndStatusInOrderByCreatedAtAscIdAsc(
                        loan.getBookId(),
                        List.of(ReservationStatus.WAITING, ReservationStatus.READY))
                .stream()
                .anyMatch(res -> !res.getStudentId().equals(loan.getStudentId()));
        if (reservedByAnotherStudent) {
            throw new ConflictException(
                    "RESERVATION_CONFLICT",
                    "Cannot renew because another student holds an active reservation for this title.");
        }

        LocalDate today = fineCalculator.today();
        LocalDate nextDueDate = loan.renew(today);

        UpdateResult loanUpdate = mongoTemplate.updateFirst(
                Query.query(
                        Criteria.where("_id").is(loan.getId())
                                .and("status").is(LoanStatus.ACTIVE)
                                .and("renewalCount").lt(Loan.MAX_RENEWALS)),
                new Update()
                        .set("dueDate", nextDueDate)
                        .inc("renewalCount", 1),
                Loan.class);
        if (loanUpdate.getModifiedCount() != 1) {
            throw new ConflictException(
                    "RENEWAL_LIMIT_REACHED",
                    "Loan renewal could not be applied because the loan state changed.");
        }

        allocationSupport.verifyBookInvariant(loan.getBookId());
        User studentUser = userRepository.findById(loan.getStudentId()).orElse(null);
        Book book = bookRepository.findById(loan.getBookId()).orElse(null);
        return loanMapper.toResponse(loan, studentUser, book);
    }

    @Transactional
    public BookResponse adjustBookStock(String bookId, int newTotalCopies) {
        Instant now = Instant.now(clock);
        allocationSupport.reconcileBookQueue(bookId, now);
        Book book = bookRepository
                .findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        int activeLoans = (int) loanRepository.countByBookIdAndStatus(bookId, LoanStatus.ACTIVE);
        int readyHolds = (int) reservationRepository.countByBookIdAndStatus(
                bookId, ReservationStatus.READY);
        book.adjustStock(newTotalCopies, activeLoans + readyHolds, now);
        bookRepository.save(book);
        allocationSupport.reconcileBookQueue(bookId, now);
        allocationSupport.verifyBookInvariant(bookId);
        Book refreshed = bookRepository
                .findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        return BookResponse.from(refreshed);
    }

    @Transactional
    public void archiveBook(String bookId) {
        Instant now = Instant.now(clock);
        allocationSupport.reconcileBookQueue(bookId, now);
        Book book = bookRepository
                .findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        int activeLoans = (int) loanRepository.countByBookIdAndStatus(bookId, LoanStatus.ACTIVE);
        int activeReservations = (int) reservationRepository.countByBookIdAndStatusIn(
                bookId, List.of(ReservationStatus.WAITING, ReservationStatus.READY));
        book.archive(activeLoans + activeReservations, now);
        bookRepository.save(book);
    }

    private User requireActiveLibrarian(String librarianId) {
        User librarianUser = userRepository
                .findById(librarianId)
                .orElseThrow(() -> new ConflictException(
                        "FORBIDDEN", "Authenticated librarian record could not be verified."));
        LibraryMember member = librarianUser.toDomainMember();
        if (!librarianUser.isActive() || !member.canManageInventory()) {
            throw new ConflictException(
                    "FORBIDDEN", "Only active librarians may perform circulation mutations.");
        }
        return librarianUser;
    }
}
