package com.libra.dto;

import java.util.List;

/**
 * Server-computed circulation, inventory, trend, demand, and top-title analytics for librarians.
 */
public record AnalyticsResponse(
        long activeTitles,
        long totalCopies,
        long availableCopies,
        long borrowedCopies,
        long activeLoans,
        long dueSoonLoans,
        long activeStudents,
        long overdueLoans,
        long returnedLoans,
        long assessedFinePaise,
        long unsettledFinePaise,
        long settledFinePaise,
        List<DailyBorrowingPoint> dailyBorrowing,
        List<CategoryDemandPoint> categoryDemand,
        List<TopBookStat> topBooks) {
}
