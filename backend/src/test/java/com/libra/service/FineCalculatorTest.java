package com.libra.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.libra.model.Loan;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class FineCalculatorTest {

    private static final ZoneId KOLKATA = ZoneId.of("Asia/Kolkata");

    @Test
    void computesZeroFineBeforeOrOnDueDateAndFiveRupeesPerOverdueDay() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-16T06:00:00Z"), KOLKATA);
        FineCalculator calculator = new FineCalculator(clock);

        LocalDate dueDate = LocalDate.of(2026, 12, 16);
        assertEquals(0L, calculator.calculateFinePaise(dueDate, LocalDate.of(2026, 12, 15)));
        assertEquals(0L, calculator.calculateFinePaise(dueDate, LocalDate.of(2026, 12, 16)));
        assertEquals(500L, calculator.calculateFinePaise(dueDate, LocalDate.of(2026, 12, 17)));
        assertEquals(1500L, calculator.calculateFinePaise(dueDate, LocalDate.of(2026, 12, 19)));
        assertEquals(LocalDate.of(2026, 12, 30), calculator.defaultDueDate(LocalDate.of(2026, 12, 16)));
    }

    @Test
    void freezesFinalFineOnReturnedLoansWhileEvaluatingActiveFinesFromClock() {
        Clock day20 = Clock.fixed(Instant.parse("2026-12-20T06:00:00Z"), KOLKATA);
        FineCalculator calculator = new FineCalculator(day20);

        LocalDate issueDate = LocalDate.of(2026, 12, 1);
        LocalDate dueDate = LocalDate.of(2026, 12, 15);

        Loan activeLoan = Loan.issue(
                "loan-active",
                "stu-1",
                "book-1",
                issueDate,
                dueDate,
                "lib-1",
                Instant.parse("2026-12-01T06:00:00Z"));

        assertTrue(activeLoan.isOverdueOn(LocalDate.of(2026, 12, 20)));
        assertFalse(activeLoan.isDueSoonOn(LocalDate.of(2026, 12, 20), 2));
        assertEquals(2500L, calculator.computeCurrentFinePaise(activeLoan));

        Loan returnedOnDay18 = Loan.issue(
                "loan-returned",
                "stu-1",
                "book-2",
                issueDate,
                dueDate,
                "lib-1",
                Instant.parse("2026-12-01T06:00:00Z"));
        returnedOnDay18.markReturned(LocalDate.of(2026, 12, 18), 1500L, "lib-1");

        // Even though clock is now Dec 20 (5 days after due date), returned fine remains frozen at Dec 18 (3 days -> 1500 paise)
        assertEquals(1500L, calculator.computeCurrentFinePaise(returnedOnDay18));
        assertEquals(3L, calculator.computeOverdueDays(returnedOnDay18));
    }

    @Test
    void detectsDueSoonWindowCorrectly() {
        LocalDate issue = LocalDate.of(2026, 12, 1);
        LocalDate due = LocalDate.of(2026, 12, 15);
        Loan loan = Loan.issue(
                "loan-soon", "stu-1", "book-1", issue, due, "lib-1", Instant.now());

        assertFalse(loan.isDueSoonOn(LocalDate.of(2026, 12, 12), 2));
        assertTrue(loan.isDueSoonOn(LocalDate.of(2026, 12, 13), 2));
        assertTrue(loan.isDueSoonOn(LocalDate.of(2026, 12, 15), 2));
        assertFalse(loan.isDueSoonOn(LocalDate.of(2026, 12, 16), 2));
    }
}
