package com.libra.search;

import com.libra.dto.BookResponse;
import com.libra.dto.BookSearchResult;
import com.libra.model.Book;
import java.util.Objects;

/**
 * Internal ranked search match produced by {@link SearchService}.
 */
public record SearchMatch(
        Book book,
        SearchMatchType matchType,
        int tier,
        int totalEditDistance,
        String matchedTitle) {

    public SearchMatch {
        Objects.requireNonNull(book, "book must not be null");
        Objects.requireNonNull(matchType, "matchType must not be null");
    }

    public BookSearchResult toSearchResult() {
        return new BookSearchResult(BookResponse.from(book), matchType.name());
    }
}
