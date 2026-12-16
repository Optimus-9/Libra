package com.libra.service;

import com.libra.dto.CategoryDemandPoint;
import com.libra.dto.ReadingInsightsResponse;
import com.libra.exception.ConflictException;
import com.libra.exception.ResourceNotFoundException;
import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.UserRepository;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Computes student personal borrowing insights from actual persisted loans and book metadata
 * in the configured {@code Asia/Kolkata} library calendar zone.
 */
@Service
public class ReadingInsightsService {

    private final UserRepository userRepository;
    private final LoanRepository loanRepository;
    private final BookRepository bookRepository;
    private final FineCalculator fineCalculator;

    public ReadingInsightsService(
            UserRepository userRepository,
            LoanRepository loanRepository,
            BookRepository bookRepository,
            FineCalculator fineCalculator) {
        this.userRepository = userRepository;
        this.loanRepository = loanRepository;
        this.bookRepository = bookRepository;
        this.fineCalculator = fineCalculator;
    }

    public ReadingInsightsResponse getInsightsForStudent(String studentId) {
        User student = userRepository
                .findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student account not found."));
        if (student.getRole() != Role.STUDENT) {
            throw new ConflictException(
                    "ROLE_CONFLICT", "Reading insights are available for student accounts only.");
        }

        LocalDate today = fineCalculator.today();
        int currentYear = today.getYear();

        List<Loan> studentLoans =
                loanRepository.findByStudentIdOrderByIssueDateDescCreatedAtDesc(studentId);
        Map<String, Book> booksById = bookRepository.findAll().stream()
                .collect(Collectors.toMap(Book::getId, Function.identity(), (a, b) -> a));

        long completedThisYear = 0L;
        long totalCompletedLoans = 0L;
        long activeLoans = 0L;
        Map<String, Long> categoryCountsMap = new HashMap<>();

        for (Loan loan : studentLoans) {
            if (loan.getStatus() == LoanStatus.ACTIVE) {
                activeLoans++;
            } else if (loan.getStatus() == LoanStatus.RETURNED) {
                totalCompletedLoans++;
                if (loan.getReturnDate() != null && loan.getReturnDate().getYear() == currentYear) {
                    completedThisYear++;
                }
            }

            Book book = booksById.get(loan.getBookId());
            if (book != null && book.getCategory() != null && !book.getCategory().isBlank()) {
                categoryCountsMap.merge(book.getCategory().trim(), 1L, Long::sum);
            }
        }

        List<CategoryDemandPoint> categoryCounts = categoryCountsMap.entrySet().stream()
                .map(entry -> new CategoryDemandPoint(entry.getKey(), entry.getValue()))
                .sorted(Comparator
                        .comparingLong(CategoryDemandPoint::count)
                        .reversed()
                        .thenComparing(p -> p.category().toLowerCase(Locale.ROOT))
                        .thenComparing(CategoryDemandPoint::category))
                .toList();

        int readingGoal = Math.max(User.MIN_READING_GOAL, student.getReadingGoal());
        int goalProgressPercent = (int) Math.min(
                100L, Math.round((completedThisYear * 100.0d) / readingGoal));

        return new ReadingInsightsResponse(
                currentYear,
                completedThisYear,
                totalCompletedLoans,
                activeLoans,
                readingGoal,
                goalProgressPercent,
                student.getPreferredCategories(),
                categoryCounts);
    }
}
