package com.libra.dto;

/**
 * Catalogue search item wrapping a {@link BookResponse} with its match classification.
 */
public record BookSearchResult(BookResponse book, String matchType) {
}
