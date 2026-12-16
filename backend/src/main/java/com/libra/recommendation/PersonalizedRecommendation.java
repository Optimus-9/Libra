package com.libra.recommendation;

import com.libra.dto.BookResponse;
import com.libra.model.Book;
import com.libra.model.Loan;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Explainable personalized recommendation strategy scoring eligible books from borrowing history,
 * explicit category preferences, tags, and global library popularity.
 */
@Component
public class PersonalizedRecommendation implements RecommendationStrategy {

    public static final int CATEGORY_OR_PREFERENCE_WEIGHT = 5;
    public static final int TOP_AUTHOR_WEIGHT = 3;
    public static final int TAG_MATCH_WEIGHT = 2;
    public static final int POPULARITY_WEIGHT = 1;

    @Override
    public List<Recommendation> recommend(RecommendationContext context) {
        List<Book> candidates = context.getEligibleCandidateBooks();
        if (candidates.isEmpty()) {
            return List.of();
        }

        StudentProfile profile = StudentProfile.from(context);
        boolean anyGlobalLoans = context.hasAnyGlobalLoans();

        List<ScoredCandidate> scored = new ArrayList<>(candidates.size());
        for (Book candidate : candidates) {
            scored.add(scoreCandidate(candidate, profile, context));
        }

        Comparator<ScoredCandidate> comparator = Comparator
                .comparingInt(ScoredCandidate::score)
                .reversed()
                .thenComparing(
                        Comparator.comparingLong(ScoredCandidate::totalLoanCount).reversed());
        if (!anyGlobalLoans) {
            comparator = comparator.thenComparing(
                    ScoredCandidate::createdAt,
                    Comparator.nullsLast(Comparator.reverseOrder()));
        }
        comparator = comparator
                .thenComparing(ScoredCandidate::normalizedTitle)
                .thenComparing(ScoredCandidate::bookId);

        return scored.stream()
                .sorted(comparator)
                .limit(context.getMaxResults())
                .map(ScoredCandidate::toRecommendation)
                .toList();
    }

    private static ScoredCandidate scoreCandidate(
            Book candidate, StudentProfile profile, RecommendationContext context) {
        int score = 0;
        List<String> reasons = new ArrayList<>();

        String normCategory = RecommendationContext.normalizeText(candidate.getCategory());
        boolean matchesTopBorrowedCategory =
                profile.topCategoryNormalized() != null
                        && profile.topCategoryNormalized().equals(normCategory);
        boolean matchesExplicitPreference =
                normCategory != null && profile.preferredCategoriesNormalized().contains(normCategory);

        if (matchesTopBorrowedCategory || matchesExplicitPreference) {
            score += CATEGORY_OR_PREFERENCE_WEIGHT;
            if (matchesTopBorrowedCategory && matchesExplicitPreference) {
                reasons.add(
                        "Matches your preferred & frequently borrowed category: "
                                + candidate.getCategory());
            } else if (matchesTopBorrowedCategory) {
                reasons.add("You frequently borrow " + candidate.getCategory() + " books");
            } else {
                reasons.add("Matches your preferred category: " + candidate.getCategory());
            }
        }

        String normAuthor = RecommendationContext.normalizeText(candidate.getAuthor());
        if (profile.topAuthorNormalized() != null && profile.topAuthorNormalized().equals(normAuthor)) {
            score += TOP_AUTHOR_WEIGHT;
            reasons.add("By your frequently borrowed author: " + candidate.getAuthor());
        }

        String matchedTag = findFirstMatchingTag(candidate.getTags(), profile.borrowedTagsNormalized());
        if (matchedTag != null) {
            score += TAG_MATCH_WEIGHT;
            reasons.add("Matches your interest in " + matchedTag);
        }

        if (context.isTopPopularBook(candidate.getId())) {
            score += POPULARITY_WEIGHT;
            reasons.add("Popular in the library");
        }

        long totalLoanCount = context.getTotalLoanCount(candidate.getId());
        if (reasons.isEmpty()) {
            if (totalLoanCount > 0) {
                reasons.add(
                        "Borrowed "
                                + totalLoanCount
                                + (totalLoanCount == 1 ? " time" : " times")
                                + " across the library");
            } else {
                reasons.add("Available on shelf in " + candidate.getCategory());
            }
        }

        return new ScoredCandidate(
                candidate,
                score,
                totalLoanCount,
                candidate.getCreatedAt(),
                candidate.getTitle().trim().toLowerCase(java.util.Locale.ROOT),
                candidate.getId(),
                reasons);
    }

    private static String findFirstMatchingTag(List<String> candidateTags, Set<String> borrowedTags) {
        if (candidateTags == null || candidateTags.isEmpty() || borrowedTags.isEmpty()) {
            return null;
        }
        for (String tag : candidateTags) {
            String normalized = RecommendationContext.normalizeText(tag);
            if (normalized != null && borrowedTags.contains(normalized)) {
                return tag.trim();
            }
        }
        return null;
    }

    private record StudentProfile(
            String topCategoryNormalized,
            String topAuthorNormalized,
            Set<String> preferredCategoriesNormalized,
            Set<String> borrowedTagsNormalized) {

        private static StudentProfile from(RecommendationContext context) {
            Map<String, Integer> categoryFreq = new HashMap<>();
            Map<String, Integer> authorFreq = new HashMap<>();
            Set<String> borrowedTags = new LinkedHashSet<>();

            Map<String, Book> booksById = context.getBooksById();
            for (Loan loan : context.getStudentLoans()) {
                Book historicalBook = booksById.get(loan.getBookId());
                if (historicalBook == null) {
                    continue;
                }
                String normCat = RecommendationContext.normalizeText(historicalBook.getCategory());
                if (normCat != null) {
                    categoryFreq.merge(normCat, 1, Integer::sum);
                }
                String normAuthor = RecommendationContext.normalizeText(historicalBook.getAuthor());
                if (normAuthor != null) {
                    authorFreq.merge(normAuthor, 1, Integer::sum);
                }
                if (historicalBook.getTags() != null) {
                    for (String tag : historicalBook.getTags()) {
                        String normTag = RecommendationContext.normalizeText(tag);
                        if (normTag != null) {
                            borrowedTags.add(normTag);
                        }
                    }
                }
            }

            Set<String> preferred = new LinkedHashSet<>();
            for (String cat : context.getStudent().getPreferredCategories()) {
                String normCat = RecommendationContext.normalizeText(cat);
                if (normCat != null) {
                    preferred.add(normCat);
                }
            }

            return new StudentProfile(
                    pickTopKey(categoryFreq),
                    pickTopKey(authorFreq),
                    Set.copyOf(preferred),
                    Set.copyOf(borrowedTags));
        }

        private static String pickTopKey(Map<String, Integer> counts) {
            return counts.entrySet().stream()
                    .max(
                            Map.Entry.<String, Integer>comparingByValue()
                                    .thenComparing(
                                            Map.Entry.comparingByKey(Comparator.reverseOrder())))
                    .map(Map.Entry::getKey)
                    .orElse(null);
        }
    }

    private record ScoredCandidate(
            Book book,
            int score,
            long totalLoanCount,
            Instant createdAt,
            String normalizedTitle,
            String bookId,
            List<String> reasons) {

        private Recommendation toRecommendation() {
            return new Recommendation(BookResponse.from(book), score, reasons);
        }
    }
}
