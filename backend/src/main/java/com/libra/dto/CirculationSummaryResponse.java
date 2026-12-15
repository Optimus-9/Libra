package com.libra.dto;

/**
 * Real-time circulation and inventory summary for the librarian desk and dashboard.
 */
public record CirculationSummaryResponse(
        long activeLoans,
        long overdueLoans,
        long dueSoonLoans,
        long returnedLoans,
        long assessedFinePaise,
        long unsettledFinePaise,
        long settledFinePaise,
        long activeTitles,
        long totalCopies,
        long availableCopies,
        long borrowedCopies,
        long activeStudents) {
}
