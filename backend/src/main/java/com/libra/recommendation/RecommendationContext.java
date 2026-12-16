package com.libra.recommendation;

import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.User;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Immutable batch-loaded recommendation context shared across {@link RecommendationStrategy} implementations.
 */
public final class RecommendationContext {

    public static final int DEFAULT_LIMIT = 5;
    private static final int TOP_POPULAR_LIMIT = 10;

    private final User student;
    private final List<Book> allBooks;
    private final Map<String, Book> booksById;
    private final List<Loan> studentLoans;
    private final Set<String> borrowedBookIds;
    private final Map<String, Long> totalLoanCountByBookId;
    private final Set<String> topPopularBookIds;
    private final int maxResults;

    public RecommendationContext(User student, List<Book> allBooks, List<Loan> allLoans, int maxResults) {
        this.student = Objects.requireNonNull(student, "student must not be null");
        this.allBooks = allBooks == null ? List.of() : List.copyOf(allBooks);
        List<Loan> safeLoans = allLoans == null ? List.of() : List.copyOf(allLoans);
        if (maxResults <= 0) {
            throw new IllegalArgumentException("maxResults must be positive.");
        }
        this.maxResults = maxResults;

        this.booksById = this.allBooks.stream()
                .collect(Collectors.toMap(Book::getId, Function.identity(), (a, b) -> a));

        this.studentLoans = safeLoans.stream()
                .filter(loan -> student.getId().equals(loan.getStudentId()))
                .toList();

        this.borrowedBookIds = this.studentLoans.stream()
                .map(Loan::getBookId)
                .collect(Collectors.toUnmodifiableSet());

        Map<String, Long> loanCounts = new HashMap<>();
        for (Loan loan : safeLoans) {
            if (loan.getBookId() != null) {
                loanCounts.merge(loan.getBookId(), 1L, Long::sum);
            }
        }
        this.totalLoanCountByBookId = Map.copyOf(loanCounts);

        this.topPopularBookIds = computeTopPopularIds(this.allBooks, this.totalLoanCountByBookId);
    }

    public RecommendationContext(User student, List<Book> allBooks, List<Loan> allLoans) {
        this(student, allBooks, allLoans, DEFAULT_LIMIT);
    }

    public User getStudent() {
        return student;
    }

    public List<Book> getAllBooks() {
        return allBooks;
    }

    public Map<String, Book> getBooksById() {
        return booksById;
    }

    public List<Loan> getStudentLoans() {
        return studentLoans;
    }

    public Set<String> getBorrowedBookIds() {
        return borrowedBookIds;
    }

    public long getTotalLoanCount(String bookId) {
        return totalLoanCountByBookId.getOrDefault(bookId, 0L);
    }

    public boolean hasAnyGlobalLoans() {
        return !totalLoanCountByBookId.isEmpty();
    }

    public boolean isTopPopularBook(String bookId) {
        return topPopularBookIds.contains(bookId);
    }

    public int getMaxResults() {
        return maxResults;
    }

    public boolean hasPersonalizationSignals() {
        boolean hasPreferredCategories = student.getPreferredCategories().stream()
                .anyMatch(c -> c != null && !c.isBlank());
        return !studentLoans.isEmpty() || hasPreferredCategories;
    }

    public List<Book> getEligibleCandidateBooks() {
        return allBooks.stream()
                .filter(book -> !book.isArchived())
                .filter(book -> book.getAvailableCopies() > 0)
                .filter(book -> !borrowedBookIds.contains(book.getId()))
                .toList();
    }

    public static String normalizeText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static Set<String> computeTopPopularIds(List<Book> books, Map<String, Long> loanCounts) {
        Set<String> topIds = new HashSet<>();
        books.stream()
                .filter(book -> loanCounts.getOrDefault(book.getId(), 0L) >= 1L)
                .sorted(Comparator
                        .comparingLong((Book b) -> loanCounts.getOrDefault(b.getId(), 0L))
                        .reversed()
                        .thenComparing(b -> b.getTitle().trim().toLowerCase(Locale.ROOT))
                        .thenComparing(Book::getId))
                .limit(TOP_POPULAR_LIMIT)
                .map(Book::getId)
                .forEach(topIds::add);
        return Set.copyOf(topIds);
    }
}
