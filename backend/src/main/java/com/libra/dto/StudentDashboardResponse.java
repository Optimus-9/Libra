package com.libra.dto;

/**
 * Student workspace circulation counters computed on the Java backend.
 */
public record StudentDashboardResponse(
        long activeLoanCount,
        long overdueCount,
        long dueSoonCount,
        long completedLoanCount,
        long currentFinePaise,
        long unsettledFinePaise,
        int maxActiveLoans) {
}
