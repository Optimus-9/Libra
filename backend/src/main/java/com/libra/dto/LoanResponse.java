package com.libra.dto;

import com.libra.model.LoanStatus;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Sanitized borrowing record DTO with server-computed overdue flags and fine totals.
 */
public record LoanResponse(
        String id,
        String studentId,
        String studentName,
        String studentCode,
        String bookId,
        String bookTitle,
        String bookAuthor,
        LocalDate issueDate,
        LocalDate dueDate,
        LocalDate returnDate,
        LoanStatus status,
        int renewalCount,
        long finePaise,
        boolean fineSettled,
        Instant fineSettledAt,
        boolean overdue,
        boolean dueSoon,
        long overdueDays) {
}
