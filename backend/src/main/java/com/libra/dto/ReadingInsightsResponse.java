package com.libra.dto;

import java.util.List;

/**
 * Student-scoped personal circulation insights using returned (completed) loan counts and subject mix.
 */
public record ReadingInsightsResponse(
        int year,
        long completedThisYear,
        long totalCompletedLoans,
        long activeLoans,
        int readingGoal,
        int goalProgressPercent,
        List<String> preferredCategories,
        List<CategoryDemandPoint> categoryCounts) {
}
