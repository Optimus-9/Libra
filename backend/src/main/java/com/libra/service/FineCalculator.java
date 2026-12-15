package com.libra.service;

import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import org.springframework.stereotype.Component;

/**
 * Authoritative Java policy calculator for loan due dates, due-soon windows, and overdue fines.
 * Policy: 14-day default loan duration, INR 5 (500 paise) per overdue calendar day in Asia/Kolkata.
 */
@Component
public class FineCalculator {

    public static final int STANDARD_LOAN_DAYS = 14;
    public static final int DUE_SOON_WINDOW_DAYS = 2;
    public static final long FINE_PER_DAY_PAISE = 500L;
    public static final ZoneId LIBRARY_ZONE = ZoneId.of("Asia/Kolkata");

    private final Clock clock;

    public FineCalculator(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), LIBRARY_ZONE);
    }

    public LocalDate defaultDueDate(LocalDate issueDate) {
        Objects.requireNonNull(issueDate, "issueDate must not be null");
        return issueDate.plusDays(STANDARD_LOAN_DAYS);
    }

    public long calculateFinePaise(LocalDate dueDate, LocalDate effectiveDate) {
        long overdueDays = calculateOverdueDays(dueDate, effectiveDate);
        return overdueDays * FINE_PER_DAY_PAISE;
    }

    public long calculateOverdueDays(LocalDate dueDate, LocalDate effectiveDate) {
        Objects.requireNonNull(dueDate, "dueDate must not be null");
        Objects.requireNonNull(effectiveDate, "effectiveDate must not be null");
        long days = ChronoUnit.DAYS.between(dueDate, effectiveDate);
        return Math.max(0L, days);
    }

    public long computeCurrentFinePaise(Loan loan) {
        Objects.requireNonNull(loan, "loan must not be null");
        if (loan.getStatus() == LoanStatus.RETURNED) {
            return loan.getFinalFinePaise();
        }
        return calculateFinePaise(loan.getDueDate(), today());
    }

    public long computeOverdueDays(Loan loan) {
        Objects.requireNonNull(loan, "loan must not be null");
        LocalDate effectiveDate =
                loan.getStatus() == LoanStatus.RETURNED && loan.getReturnDate() != null
                        ? loan.getReturnDate()
                        : today();
        return calculateOverdueDays(loan.getDueDate(), effectiveDate);
    }
}
