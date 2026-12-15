package com.libra.service;

import com.libra.dto.LoanResponse;
import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.User;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

/**
 * Maps {@link Loan} persistence entities and related member/book metadata to {@link LoanResponse} DTOs.
 */
@Component
public class LoanMapper {

    private final FineCalculator fineCalculator;

    public LoanMapper(FineCalculator fineCalculator) {
        this.fineCalculator = fineCalculator;
    }

    public LoanResponse toResponse(Loan loan, User student, Book book) {
        LocalDate today = fineCalculator.today();
        String studentName = student != null ? student.getName() : "Unknown Student";
        String studentCode = student != null ? student.getStudentCode() : null;
        String bookTitle = book != null ? book.getTitle() : "Unknown Title";
        String bookAuthor = book != null ? book.getAuthor() : "Unknown Author";
        long finePaise = fineCalculator.computeCurrentFinePaise(loan);
        boolean overdue = loan.isOverdueOn(today);
        boolean dueSoon = loan.isDueSoonOn(today, FineCalculator.DUE_SOON_WINDOW_DAYS);
        long overdueDays = fineCalculator.computeOverdueDays(loan);

        return new LoanResponse(
                loan.getId(),
                loan.getStudentId(),
                studentName,
                studentCode,
                loan.getBookId(),
                bookTitle,
                bookAuthor,
                loan.getIssueDate(),
                loan.getDueDate(),
                loan.getReturnDate(),
                loan.getStatus(),
                loan.getRenewalCount(),
                finePaise,
                loan.isFineSettled(),
                loan.getFineSettledAt(),
                overdue,
                dueSoon,
                overdueDays);
    }
}
