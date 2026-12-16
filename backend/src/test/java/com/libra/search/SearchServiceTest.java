package com.libra.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.libra.model.Book;
import com.libra.model.ShelfLocation;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class SearchServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");

    private final SearchService searchService = new SearchService();

    private List<Book> sampleCatalogue() {
        return List.of(
                book("book-001", "Effective Java", "Joshua Bloch", "9780134685991", "Programming", List.of("java", "oop")),
                book("book-002", "Head First Java", "Kathy Sierra & Bert Bates", "9780596009205", "Programming", List.of("java", "fundamentals")),
                book("book-004", "Python Programming", "A. N. Kulkarni", null, "Programming", List.of("python", "scripting")),
                book("book-008", "Spring Boot in Practice", "Somnath Musib", null, "Programming", List.of("java", "spring boot")),
                book("book-009", "Modern JavaScript Foundations", "R. K. Deshmukh", null, "Programming", List.of("javascript", "web")),
                book("book-010", "Introduction to Algorithms", "Thomas H. Cormen et al.", "9780262046305", "Computer Science", List.of("algorithms", "data structures")),
                book("book-028", "Quantum Mechanics Essentials", "H. Narayanan", null, "Science", List.of("quantum", "physics")));
    }

    @Test
    void ranksExactTitleIsbnPrefixContainsAuthorAndTagsBeforeFuzzy() {
        List<Book> books = List.of(
                book("b-tag", "Clean Design", "Someone", null, "Programming", List.of("java")),
                book("b-author", "Design Patterns", "Java Author", null, "Programming", List.of("design")),
                book("b-contains", "Effective Java", "Joshua Bloch", "9780134685991", "Programming", List.of("java")),
                book("b-starts", "Java Concurrency", "Brian Goetz", null, "Programming", List.of("threads")),
                book("b-exact", "Java", "Oracle Press", null, "Programming", List.of("language")));

        List<SearchMatch> results = searchService.search(books, "  JAVA! ");
        assertEquals(5, results.size());
        assertEquals("b-exact", results.get(0).book().getId());
        assertEquals(SearchMatchType.EXACT, results.get(0).matchType());
        assertEquals("b-starts", results.get(1).book().getId());
        assertEquals(SearchMatchType.PARTIAL, results.get(1).matchType());
        assertEquals("b-contains", results.get(2).book().getId());
        assertEquals("b-author", results.get(3).book().getId());
        assertEquals("b-tag", results.get(4).book().getId());

        List<SearchMatch> isbnResults = searchService.search(books, "978-0-13-468599-1");
        assertEquals(1, isbnResults.size());
        assertEquals("b-contains", isbnResults.get(0).book().getId());
        assertEquals(SearchMatchType.EXACT, isbnResults.get(0).matchType());
    }

    @Test
    void supportsDocumentedTypoQueriesAndAdjacentTranspositions() {
        List<Book> catalogue = sampleCatalogue();

        List<SearchMatch> pythonTypo = searchService.search(catalogue, "Pythn Programing");
        assertEquals(1, pythonTypo.size());
        assertEquals("book-004", pythonTypo.get(0).book().getId());
        assertEquals(SearchMatchType.FUZZY, pythonTypo.get(0).matchType());

        List<SearchMatch> algoTypo = searchService.search(catalogue, "Algrithms");
        assertEquals(1, algoTypo.size());
        assertEquals("book-010", algoTypo.get(0).book().getId());
        assertEquals(SearchMatchType.FUZZY, algoTypo.get(0).matchType());

        List<SearchMatch> javaSwap = searchService.search(catalogue, "Jvaa");
        assertEquals(3, javaSwap.size());
        assertEquals(
                List.of("book-001", "book-002", "book-008"),
                javaSwap.stream().map(m -> m.book().getId()).toList());
        assertTrue(javaSwap.stream().allMatch(m -> m.matchType() == SearchMatchType.FUZZY));
    }

    @Test
    void enforcesAllMeaningfulTokensNoFuzzyIsbnLengthThresholdsAndLimitOverload() {
        List<Book> catalogue = sampleCatalogue();

        // Unrelated query returns nothing
        assertTrue(searchService.search(catalogue, "astronomy dinosaur").isEmpty());

        // Partial match + unmatched token returns nothing
        assertTrue(searchService.search(catalogue, "Python Dinosaur").isEmpty());

        // No fuzzy ISBN matching (1 digit off from 9780134685991)
        assertTrue(searchService.search(catalogue, "9780134685992").isEmpty());

        // Short length 1-2 tokens require exact/substring match (threshold 0)
        assertTrue(searchService.search(catalogue, "jz").isEmpty());

        // Length 3-5 threshold is 1 (2 edits on length 5 "pytzz" vs "python" is rejected)
        assertTrue(searchService.search(catalogue, "pytzz").isEmpty());

        // Overloaded search with explicit limit
        List<SearchMatch> limited = searchService.search(catalogue, "Jvaa", 2);
        assertEquals(2, limited.size());
    }

    @Test
    void enforcesThreeAndSixCharThresholdBoundariesPartialIsbnAndDeterministicTieOrder() {
        List<Book> books = List.of(
                book("b-beta", "Python Beta Guide", "Author B", "9780134685991", "Programming", List.of("python")),
                book("b-alpha-2", "Python Alpha", "Author A", null, "Programming", List.of("python")),
                book("b-alpha-1", "Python Alpha", "Author A", null, "Programming", List.of("python")),
                book("b-java", "Core Java", "Author J", null, "Programming", List.of("java")));

        // Length 3 token ("jva") has threshold 1 -> matches "java" (edit distance 1)
        List<SearchMatch> threeCharFuzzy = searchService.search(books, "jva");
        assertEquals(1, threeCharFuzzy.size());
        assertEquals("b-java", threeCharFuzzy.get(0).book().getId());
        assertEquals(SearchMatchType.FUZZY, threeCharFuzzy.get(0).matchType());

        // Length 6 token ("pytxnn") has threshold 2 -> matches "python" (edit distance 2)
        // Equal tier (FUZZY) and equal distance (2) sort by normalized title asc, then id asc
        List<SearchMatch> sixCharFuzzy = searchService.search(books, "pytxnn");
        assertEquals(3, sixCharFuzzy.size());
        assertEquals(
                List.of("b-alpha-1", "b-alpha-2", "b-beta"),
                sixCharFuzzy.stream().map(m -> m.book().getId()).toList());

        // Partial ISBN (>=5 numeric chars) matches as PARTIAL, never fuzzy
        List<SearchMatch> partialIsbn = searchService.search(books, "13468599");
        assertEquals(1, partialIsbn.size());
        assertEquals("b-beta", partialIsbn.get(0).book().getId());
        assertEquals(SearchMatchType.PARTIAL, partialIsbn.get(0).matchType());
    }

    private static Book book(
            String id, String title, String author, String isbn, String category, List<String> tags) {
        return new Book(
                id,
                title,
                author,
                isbn,
                category,
                tags,
                "Description for " + title,
                null,
                new ShelfLocation("1", "R-01", "A"),
                3,
                3,
                false,
                NOW,
                NOW);
    }
}
