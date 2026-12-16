package com.libra.search;

import com.libra.model.Book;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * Typo-tolerant Java catalogue search supporting exact, substring/token partial,
 * and length-bounded Damerau-Levenshtein (optimal string alignment) fuzzy matching.
 */
@Service
public class SearchService {

    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");
    private static final Pattern ISBN_ONLY = Pattern.compile("^[0-9]{8,13}x?$");

    public static final Comparator<SearchMatch> RELEVANCE_COMPARATOR = Comparator
            .comparingInt(SearchMatch::tier)
            .thenComparingInt(SearchMatch::totalEditDistance)
            .thenComparing(m -> m.book().getTitle().trim().toLowerCase(Locale.ROOT))
            .thenComparing(m -> m.book().getId());

    public List<SearchMatch> search(List<Book> candidates, String rawQuery) {
        if (candidates == null || candidates.isEmpty() || rawQuery == null || rawQuery.isBlank()) {
            return List.of();
        }
        return search(candidates, rawQuery, candidates.size());
    }

    /**
     * Overloaded search accepting an explicit maximum result limit.
     */
    public List<SearchMatch> search(List<Book> candidates, String rawQuery, int maxResults) {
        if (candidates == null || candidates.isEmpty() || rawQuery == null || rawQuery.isBlank() || maxResults <= 0) {
            return List.of();
        }

        String normalizedQuery = normalizeText(rawQuery);
        String compactQuery = compactIdentifier(rawQuery);
        List<String> queryTokens = tokenize(normalizedQuery);
        if (normalizedQuery.isEmpty() && compactQuery.isEmpty()) {
            return List.of();
        }

        List<SearchMatch> matches = new ArrayList<>();
        for (Book book : candidates) {
            SearchMatch match = evaluateBook(book, normalizedQuery, compactQuery, queryTokens);
            if (match != null) {
                matches.add(match);
            }
        }

        return matches.stream()
                .sorted(RELEVANCE_COMPARATOR)
                .limit(maxResults)
                .toList();
    }

    private SearchMatch evaluateBook(
            Book book,
            String normalizedQuery,
            String compactQuery,
            List<String> queryTokens) {
        String normalizedTitle = normalizeText(book.getTitle());
        String normalizedAuthor = normalizeText(book.getAuthor());
        String normalizedCategory = normalizeText(book.getCategory());
        String bookIsbn = book.getIsbn() != null ? book.getIsbn().toLowerCase(Locale.ROOT) : null;

        // Tier 0: Exact normalized title or exact ISBN
        if ((!normalizedQuery.isEmpty() && normalizedTitle.equals(normalizedQuery))
                || (bookIsbn != null && !compactQuery.isEmpty() && bookIsbn.equals(compactQuery))) {
            return new SearchMatch(book, SearchMatchType.EXACT, 0, 0, book.getTitle());
        }

        // Partial ISBN substring match (never fuzzy)
        boolean numericIsbnQuery = !compactQuery.isEmpty() && ISBN_ONLY.matcher(compactQuery).matches();
        if (bookIsbn != null && compactQuery.length() >= 5 && compactQuery.matches("^[0-9]+x?$")
                && bookIsbn.contains(compactQuery)) {
            return new SearchMatch(book, SearchMatchType.PARTIAL, 4, 0, book.getTitle());
        }

        if (queryTokens.isEmpty()) {
            return null;
        }

        List<String> titleTokens = tokenize(normalizedTitle);
        List<String> authorTokens = tokenize(normalizedAuthor);

        // Tier 1: Title starts-with
        if (!normalizedQuery.isEmpty() && normalizedTitle.startsWith(normalizedQuery)) {
            return new SearchMatch(book, SearchMatchType.PARTIAL, 1, 0, book.getTitle());
        }

        // Tier 2: Title contains or all query tokens match title tokens directly
        if (!normalizedQuery.isEmpty()
                && (normalizedTitle.contains(normalizedQuery)
                        || allTokensMatchDirectly(queryTokens, titleTokens))) {
            return new SearchMatch(book, SearchMatchType.PARTIAL, 2, 0, book.getTitle());
        }

        // Tier 3: Author contains or all query tokens match author tokens directly
        if (!normalizedQuery.isEmpty()
                && (normalizedAuthor.contains(normalizedQuery)
                        || allTokensMatchDirectly(queryTokens, authorTokens))) {
            return new SearchMatch(book, SearchMatchType.PARTIAL, 3, 0, book.getTitle());
        }

        // Build full searchable non-ISBN token pool (title, author, tags, category)
        Set<String> allCandidateTokens = new LinkedHashSet<>(titleTokens);
        allCandidateTokens.addAll(authorTokens);
        allCandidateTokens.addAll(tokenize(normalizedCategory));
        if (book.getTags() != null) {
            for (String tag : book.getTags()) {
                allCandidateTokens.addAll(tokenize(normalizeText(tag)));
            }
        }

        // Tier 4: Direct token matches across tags/category/combined fields
        if (allTokensMatchDirectly(queryTokens, allCandidateTokens)) {
            return new SearchMatch(book, SearchMatchType.PARTIAL, 4, 0, book.getTitle());
        }

        // Do not run fuzzy matching on ISBN-like queries
        if (numericIsbnQuery) {
            return null;
        }

        // Tier 5: Fuzzy match across meaningful tokens (every query token must match)
        int totalDistance = 0;
        for (String queryToken : queryTokens) {
            int tokenCost = bestTokenDistance(queryToken, allCandidateTokens);
            if (tokenCost < 0) {
                return null;
            }
            totalDistance += tokenCost;
        }

        if (totalDistance == 0) {
            return new SearchMatch(book, SearchMatchType.PARTIAL, 4, 0, book.getTitle());
        }
        return new SearchMatch(book, SearchMatchType.FUZZY, 5, totalDistance, book.getTitle());
    }

    private static boolean allTokensMatchDirectly(
            List<String> queryTokens, Iterable<String> candidateTokens) {
        for (String qt : queryTokens) {
            boolean matched = false;
            for (String ct : candidateTokens) {
                if (ct.contains(qt)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                return false;
            }
        }
        return true;
    }

    private static int bestTokenDistance(String queryToken, Set<String> candidateTokens) {
        for (String ct : candidateTokens) {
            if (ct.contains(queryToken)) {
                return 0;
            }
        }

        int threshold = fuzzyThreshold(queryToken.length());
        if (threshold == 0) {
            return -1;
        }

        int best = Integer.MAX_VALUE;
        for (String ct : candidateTokens) {
            if (ct.length() < 3) {
                continue;
            }
            if (Math.abs(queryToken.length() - ct.length()) > threshold) {
                continue;
            }
            int distance = damerauLevenshtein(queryToken, ct);
            if (distance <= threshold && distance < best) {
                best = distance;
            }
        }
        return best == Integer.MAX_VALUE ? -1 : best;
    }

    static int fuzzyThreshold(int tokenLength) {
        if (tokenLength <= 2) {
            return 0;
        }
        if (tokenLength <= 5) {
            return 1;
        }
        return 2;
    }

    /**
     * Optimal String Alignment (restricted Damerau-Levenshtein) distance where adjacent
     * character transpositions have cost 1.
     */
    static int damerauLevenshtein(String source, String target) {
        int m = source.length();
        int n = target.length();
        int[][] dp = new int[m + 1][n + 1];

        for (int i = 0; i <= m; i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= n; j++) {
            dp[0][j] = j;
        }

        for (int i = 1; i <= m; i++) {
            char sChar = source.charAt(i - 1);
            for (int j = 1; j <= n; j++) {
                char tChar = target.charAt(j - 1);
                int cost = sChar == tChar ? 0 : 1;

                int min = Math.min(
                        Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + cost);

                if (i > 1 && j > 1
                        && sChar == target.charAt(j - 2)
                        && source.charAt(i - 2) == tChar) {
                    min = Math.min(min, dp[i - 2][j - 2] + 1);
                }
                dp[i][j] = min;
            }
        }
        return dp[m][n];
    }

    static String normalizeText(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        return NON_ALNUM.matcher(lower).replaceAll(" ").trim();
    }

    static List<String> tokenize(String normalized) {
        if (normalized == null || normalized.isEmpty()) {
            return List.of();
        }
        String[] parts = normalized.split("\\s+");
        List<String> tokens = new ArrayList<>(parts.length);
        for (String part : parts) {
            if (!part.isBlank()) {
                tokens.add(part);
            }
        }
        return tokens;
    }

    static String compactIdentifier(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().replaceAll("[\\s-]+", "").toLowerCase(Locale.ROOT);
    }
}
