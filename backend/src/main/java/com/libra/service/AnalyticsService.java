package com.libra.service;

import com.libra.dto.AnalyticsResponse;
import com.libra.dto.CategoryDemandPoint;
import com.libra.dto.DailyBorrowingPoint;
import com.libra.dto.TopBookStat;
import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import com.libra.model.ReservationStatus;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.ReservationRepository;
import com.libra.repository.UserRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Computes authoritative librarian analytics from persisted books, members, and loans
 * using the injected {@link FineCalculator} library calendar zone ({@code Asia/Kolkata}).
 */
@Service
public class AnalyticsService {

    private static final int TREND_DAYS = 7;
    private static final int TOP_TITLES_LIMIT = 5;

    private final BookRepository bookRepository;
    private final LoanRepository loanRepository;
    private final UserRepository userRepository;
    private final ReservationRepository reservationRepository;
    private final CirculationCoordinator circulationCoordinator;
    private final FineCalculator fineCalculator;

    public AnalyticsService(
            BookRepository bookRepository,
            LoanRepository loanRepository,
            UserRepository userRepository,
            ReservationRepository reservationRepository,
            CirculationCoordinator circulationCoordinator,
            FineCalculator fineCalculator) {
        this.bookRepository = bookRepository;
        this.loanRepository = loanRepository;
        this.userRepository = userRepository;
        this.reservationRepository = reservationRepository;
        this.circulationCoordinator = circulationCoordinator;
        this.fineCalculator = fineCalculator;
    }

    public AnalyticsResponse getAnalytics() {
        circulationCoordinator.reconcileExpiredReservationsIfAny();
        List<Book> allBooks = bookRepository.findAll();
        List<Loan> allLoans = loanRepository.findAll();
        List<User> allUsers = userRepository.findAll();
        LocalDate today = fineCalculator.today();

        Map<String, Book> booksById = allBooks.stream()
                .collect(Collectors.toMap(Book::getId, Function.identity(), (a, b) -> a));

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
        long heldCopies = reservationRepository.findByStatus(ReservationStatus.READY).stream()
                .filter(res -> {
                    Book b = booksById.get(res.getBookId());
                    return b != null && !b.isArchived();
                })
                .count();
        long borrowedCopies = Math.max(0L, totalCopies - availableCopies - heldCopies);

        long activeStudents = allUsers.stream()
                .filter(u -> u.getRole() == Role.STUDENT && u.isActive())
                .count();

        long activeLoans = 0;
        long dueSoonLoans = 0;
        long overdueLoans = 0;
        long returnedLoans = 0;
        long assessedFinePaise = 0;
        long unsettledFinePaise = 0;
        long settledFinePaise = 0;

        Map<LocalDate, Long> loansByIssueDate = new HashMap<>();
        Map<String, Long> loansByCategory = new HashMap<>();
        Map<String, Long> loansByBookId = new HashMap<>();

        LocalDate windowStart = today.minusDays(TREND_DAYS - 1L);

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

            LocalDate issueDate = loan.getIssueDate();
            if (issueDate != null && !issueDate.isBefore(windowStart) && !issueDate.isAfter(today)) {
                loansByIssueDate.merge(issueDate, 1L, Long::sum);
            }

            if (loan.getBookId() != null) {
                loansByBookId.merge(loan.getBookId(), 1L, Long::sum);
                Book book = booksById.get(loan.getBookId());
                if (book != null && book.getCategory() != null && !book.getCategory().isBlank()) {
                    loansByCategory.merge(book.getCategory().trim(), 1L, Long::sum);
                }
            }
        }

        List<DailyBorrowingPoint> dailyBorrowing = new ArrayList<>(TREND_DAYS);
        for (int offset = TREND_DAYS - 1; offset >= 0; offset--) {
            LocalDate day = today.minusDays(offset);
            dailyBorrowing.add(new DailyBorrowingPoint(day, loansByIssueDate.getOrDefault(day, 0L)));
        }

        List<CategoryDemandPoint> categoryDemand = loansByCategory.entrySet().stream()
                .map(entry -> new CategoryDemandPoint(entry.getKey(), entry.getValue()))
                .sorted(Comparator
                        .comparingLong(CategoryDemandPoint::count)
                        .reversed()
                        .thenComparing(p -> p.category().toLowerCase(Locale.ROOT))
                        .thenComparing(CategoryDemandPoint::category))
                .toList();

        List<TopBookStat> topBooks = loansByBookId.entrySet().stream()
                .map(entry -> {
                    String bookId = entry.getKey();
                    Book book = booksById.get(bookId);
                    String title = book != null ? book.getTitle() : "Unknown Title";
                    String author = book != null ? book.getAuthor() : "Unknown Author";
                    String category = book != null ? book.getCategory() : "Uncategorized";
                    boolean archived = book != null && book.isArchived();
                    return new TopBookStat(bookId, title, author, category, archived, entry.getValue());
                })
                .sorted(Comparator
                        .comparingLong(TopBookStat::count)
                        .reversed()
                        .thenComparing(b -> b.title().trim().toLowerCase(Locale.ROOT))
                        .thenComparing(TopBookStat::bookId))
                .limit(TOP_TITLES_LIMIT)
                .toList();

        return new AnalyticsResponse(
                activeTitles,
                totalCopies,
                availableCopies,
                heldCopies,
                borrowedCopies,
                activeLoans,
                dueSoonLoans,
                activeStudents,
                overdueLoans,
                returnedLoans,
                assessedFinePaise,
                unsettledFinePaise,
                settledFinePaise,
                List.copyOf(dailyBorrowing),
                categoryDemand,
                topBooks);
    }
}
