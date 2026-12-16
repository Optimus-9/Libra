package com.libra.dto;

import java.time.LocalDate;

/**
 * Single calendar-day borrowing count for the 7-day trend chart.
 */
public record DailyBorrowingPoint(LocalDate date, long count) {
}
