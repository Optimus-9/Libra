package com.libra.recommendation;

import com.libra.dto.BookResponse;
import java.util.List;
import java.util.Objects;

/**
 * Explainable book recommendation result containing the DTO, ranking score, and truthful reasons.
 */
public record Recommendation(BookResponse book, int score, List<String> reasons) {

    public Recommendation {
        Objects.requireNonNull(book, "book must not be null");
        reasons = reasons == null ? List.of() : List.copyOf(reasons);
    }
}
