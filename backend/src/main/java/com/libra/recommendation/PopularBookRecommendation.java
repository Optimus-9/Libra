package com.libra.recommendation;

import com.libra.dto.BookResponse;
import com.libra.model.Book;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Cold-start recommendation strategy ranking eligible available titles by global borrowing
 * popularity, falling back to newest available titles when no circulation history exists.
 */
@Component
public class PopularBookRecommendation implements RecommendationStrategy {

    @Override
    public List<Recommendation> recommend(RecommendationContext context) {
        List<Book> candidates = context.getEligibleCandidateBooks();
        if (candidates.isEmpty()) {
            return List.of();
        }

        Comparator<Book> comparator = Comparator
                .comparingLong((Book book) -> context.getTotalLoanCount(book.getId()))
                .reversed()
                .thenComparing(
                        Book::getCreatedAt,
                        Comparator.nullsLast(Comparator.<Instant>reverseOrder()))
                .thenComparing(Book::getId);

        return candidates.stream()
                .sorted(comparator)
                .limit(context.getMaxResults())
                .map(book -> toRecommendation(book, context))
                .toList();
    }

    private static Recommendation toRecommendation(Book book, RecommendationContext context) {
        long loanCount = context.getTotalLoanCount(book.getId());
        String reason = loanCount > 0
                ? "Popular in the library ("
                        + loanCount
                        + (loanCount == 1 ? " total loan)" : " total loans)")
                : "Available now — recently added to the library";
        int score = (int) Math.min(Integer.MAX_VALUE, loanCount);
        return new Recommendation(BookResponse.from(book), score, List.of(reason));
    }
}
