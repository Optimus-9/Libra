package com.libra.dto;

/**
 * Non-sensitive library-wide catalogue availability totals exposed to students and librarians.
 * Archived book count is populated only for librarian callers ({@code null} for students).
 */
public record CatalogueSummaryResponse(
        long activeTitles,
        Long archivedTitles,
        long totalCopies,
        long availableCopies,
        long onLoanCopies,
        long heldForCollectionCopies) {
}
