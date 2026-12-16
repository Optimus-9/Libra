package com.libra.service;

import com.libra.dto.CirculationSummaryResponse;
import com.libra.dto.LoanResponse;
import com.libra.dto.PageResponse;
import com.libra.dto.StudentDashboardResponse;
import com.libra.exception.ValidationException;
import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import com.libra.model.ReservationStatus;
import com.libra.model.Role;
import com.libra.model.Student;
import com.libra.model.User;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.ReservationRepository;
import com.libra.repository.UserRepository;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Read-only circulation queries, student personal dashboard counters, and librarian circulation summaries.
 */
@Service
public class LoanQueryService {

    private static final Comparator<Loan> NEWEST_FIRST = Comparator
            .comparing(Loan::getIssueDate)
            .reversed()
            .thenComparing(Loan::getCreatedAt, Comparator.reverseOrder())
            .thenComparing(Loan::getId, Comparator.reverseOrder());

    private final LoanRepository loanRepository;
    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final ReservationRepository reservationRepository;
    private final CirculationCoordinator circulationCoordinator;
    private final FineCalculator fineCalculator;
    private final LoanMapper loanMapper;

    public LoanQueryService(
            LoanRepository loanRepository,
            BookRepository bookRepository,
            UserRepository userRepository,
            ReservationRepository reservationRepository,
            CirculationCoordinator circulationCoordinator,
            FineCalculator fineCalculator,
            LoanMapper loanMapper) {
        this.loanRepository = loanRepository;
        this.bookRepository = bookRepository;
        this.userRepository = userRepository;
        this.reservationRepository = reservationRepository;
        this.circulationCoordinator = circulationCoordinator;
        this.fineCalculator = fineCalculator;
        this.loanMapper = loanMapper;
    }

    public PageResponse<LoanResponse> listLoans(
            String statusParam,
            boolean overdueOnly,
            boolean unsettledFineOnly,
            String studentId,
            String bookId,
            String q,
            int page,
            int size) {
        PaginationSupport.validatePageRequest(page, size);
        LoanStatus statusFilter = parseOptionalStatus(statusParam);
        String trimmedStudentId = trimToNull(studentId);
        String trimmedBookId = trimToNull(bookId);
        String normalizedQuery = q != null && !q.isBlank() ? q.trim().toLowerCase(Locale.ROOT) : null;

        List<Loan> allLoans = statusFilter != null
                ? loanRepository.findByStatus(statusFilter)
                : loanRepository.findAll();

        Map<String, User> usersById = userRepository.findAll().stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
        Map<String, Book> booksById = bookRepository.findAll().stream()
                .collect(Collectors.toMap(Book::getId, Function.identity(), (a, b) -> a));

        LocalDate today = fineCalculator.today();

        List<LoanResponse> filtered = allLoans.stream()
                .filter(loan -> trimmedStudentId == null || trimmedStudentId.equals(loan.getStudentId()))
                .filter(loan -> trimmedBookId == null || trimmedBookId.equals(loan.getBookId()))
                .filter(loan -> !overdueOnly || loan.isOverdueOn(today))
                .filter(loan -> !unsettledFineOnly || hasUnsettledFine(loan, today))
                .sorted(NEWEST_FIRST)
                .map(loan -> loanMapper.toResponse(
                        loan, usersById.get(loan.getStudentId()), booksById.get(loan.getBookId())))
                .filter(dto -> matchesQuery(dto, normalizedQuery))
                .toList();

        return PaginationSupport.slice(filtered, page, size);
    }

    public List<LoanResponse> listStudentLoans(String studentId, String statusParam) {
        LoanStatus statusFilter = parseOptionalStatus(statusParam);
        List<Loan> loans = statusFilter != null
                ? loanRepository.findByStudentIdAndStatusOrderByIssueDateDescCreatedAtDesc(
                        studentId, statusFilter)
                : loanRepository.findByStudentIdOrderByIssueDateDescCreatedAtDesc(studentId);

        Map<String, Book> booksById = bookRepository.findAll().stream()
                .collect(Collectors.toMap(Book::getId, Function.identity(), (a, b) -> a));
        User student = userRepository.findById(studentId).orElse(null);

        return loans.stream()
                .sorted(NEWEST_FIRST)
                .map(loan -> loanMapper.toResponse(loan, student, booksById.get(loan.getBookId())))
                .toList();
    }

    public StudentDashboardResponse getStudentDashboard(String studentId) {
        List<Loan> loans = loanRepository.findByStudentIdOrderByIssueDateDescCreatedAtDesc(studentId);
        LocalDate today = fineCalculator.today();

        long activeCount = 0;
        long overdueCount = 0;
        long dueSoonCount = 0;
        long completedCount = 0;
        long currentFinePaise = 0;
        long unsettledFinePaise = 0;

        for (Loan loan : loans) {
            if (loan.getStatus() == LoanStatus.ACTIVE) {
                activeCount++;
                if (loan.isOverdueOn(today)) {
                    overdueCount++;
                } else if (loan.isDueSoonOn(today, FineCalculator.DUE_SOON_WINDOW_DAYS)) {
                    dueSoonCount++;
                }
                long activeFine = fineCalculator.computeCurrentFinePaise(loan);
                currentFinePaise += activeFine;
            } else if (loan.getStatus() == LoanStatus.RETURNED) {
                completedCount++;
                if (loan.getFinalFinePaise() > 0 && !loan.isFineSettled()) {
                    unsettledFinePaise += loan.getFinalFinePaise();
                }
            }
        }

        return new StudentDashboardResponse(
                activeCount,
                overdueCount,
                dueSoonCount,
                completedCount,
                currentFinePaise,
                unsettledFinePaise,
                Student.MAX_ACTIVE_LOANS);
    }

    public CirculationSummaryResponse getCirculationSummary() {
        circulationCoordinator.reconcileExpiredReservationsIfAny();
        List<Loan> allLoans = loanRepository.findAll();
        List<Book> allBooks = bookRepository.findAll();
        List<User> allUsers = userRepository.findAll();
        LocalDate today = fineCalculator.today();

        long activeLoans = 0;
        long overdueLoans = 0;
        long dueSoonLoans = 0;
        long returnedLoans = 0;
        long assessedFinePaise = 0;
        long unsettledFinePaise = 0;
        long settledFinePaise = 0;

        for (Loan loan : allLoans) {
            if (loan.getStatus() == LoanStatus.ACTIVE) {
                activeLoans++;
                if (loan.isOverdueOn(today)) {
                    overdueLoans++;
                } else if (loan.isDueSoonOn(today, FineCalculator.DUE_SOON_WINDOW_DAYS)) {
                    dueSoonLoans++;
                }
            } else if (loan.getStatus() == LoanStatus.RETURNED) {
                returnedLoans++;
                long fine = loan.getFinalFinePaise();
                assessedFinePaise += fine;
                if (fine > 0) {
                    if (loan.isFineSettled()) {
                        settledFinePaise += fine;
                    } else {
                        unsettledFinePaise += fine;
                    }
                }
            }
        }

        long activeTitles = 0;
        long totalCopies = 0;
        long availableCopies = 0;
        for (Book book : allBooks) {
            if (!book.isArchived()) {
                activeTitles++;
                totalCopies += book.getTotalCopies();
                availableCopies += book.getAvailableCopies();
            }
        }

        Map<String, Book> booksById = allBooks.stream()
                .collect(Collectors.toMap(Book::getId, Function.identity(), (a, b) -> a));
        long heldCopies = reservationRepository.findByStatus(ReservationStatus.READY).stream()
                .filter(res -> {
                    Book b = booksById.get(res.getBookId());
                    return b != null && !b.isArchived();
                })
                .count();
        long activeStudents = allUsers.stream()
                .filter(u -> u.getRole() == Role.STUDENT && u.isActive())
                .count();

        return new CirculationSummaryResponse(
                activeLoans,
                overdueLoans,
                dueSoonLoans,
                returnedLoans,
                assessedFinePaise,
                unsettledFinePaise,
                settledFinePaise,
                activeTitles,
                totalCopies,
                availableCopies,
                Math.max(0, totalCopies - availableCopies - heldCopies),
                activeStudents);
    }

    private boolean hasUnsettledFine(Loan loan, LocalDate today) {
        if (loan.getStatus() == LoanStatus.RETURNED) {
            return loan.getFinalFinePaise() > 0 && !loan.isFineSettled();
        }
        return fineCalculator.calculateFinePaise(loan.getDueDate(), today) > 0;
    }

    private static boolean matchesQuery(LoanResponse dto, String normalizedQuery) {
        if (normalizedQuery == null) {
            return true;
        }
        return containsIgnoreCase(dto.studentName(), normalizedQuery)
                || containsIgnoreCase(dto.studentCode(), normalizedQuery)
                || containsIgnoreCase(dto.bookTitle(), normalizedQuery)
                || containsIgnoreCase(dto.bookAuthor(), normalizedQuery);
    }

    private static boolean containsIgnoreCase(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static LoanStatus parseOptionalStatus(String statusParam) {
        if (statusParam == null || statusParam.isBlank()) {
            return null;
        }
        try {
            return LoanStatus.valueOf(statusParam.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ValidationException(
                    "Invalid loan status filter. Allowed values: ACTIVE, RETURNED.",
                    Map.of("status", "Allowed values: ACTIVE, RETURNED."));
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
