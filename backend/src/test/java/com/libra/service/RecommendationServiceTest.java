package com.libra.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.libra.exception.ConflictException;
import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import com.libra.model.ShelfLocation;
import com.libra.model.User;
import com.libra.recommendation.PersonalizedRecommendation;
import com.libra.recommendation.PopularBookRecommendation;
import com.libra.recommendation.Recommendation;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RecommendationServiceTest {

    private static final Instant BASE = Instant.parse("2026-12-10T10:00:00Z");

    private UserRepository userRepository;
    private BookRepository bookRepository;
    private LoanRepository loanRepository;
    private RecommendationService recommendationService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        bookRepository = mock(BookRepository.class);
        loanRepository = mock(LoanRepository.class);
        recommendationService = new RecommendationService(
                userRepository,
                bookRepository,
                loanRepository,
                new PersonalizedRecommendation(),
                new PopularBookRecommendation());
    }

    @Test
    void personalizedScoringAppliesWeightsOnceEachAndBreaksTiesDeterministically() {
        User student = User.createStudent(
                "stu-1",
                "ananya@example.test",
                "Ananya Verma",
                "hash",
                "Computer Science",
                "STU-001",
                List.of("Programming"),
                BASE);

        Book pastBorrowed = book(
                "book-past", "Effective Java", "Joshua Bloch", "Programming", List.of("Java", " "), 3, false, BASE);
        Book pastBorrowed2 = book(
                "book-past-2", "Java Puzzlers", "Joshua Bloch", "Programming", List.of("java"), 2, false, BASE);

        // Matches: top/preferred category (+5 once), top author (+3), tag "java" (+2), popular (+1) = 11
        Book topMatch = book(
                "book-a", "Bloch on Modules", "Joshua Bloch", "Programming", List.of("JAVA", "modules"), 2, false, BASE);
        // Matches: category/pref (+5) + tag (+2) + popular (+1) = 8
        Book catTagPop = book(
                "book-b", "Clean Java", "Martin", "Programming", List.of("java"), 2, false, BASE);
        // Same score 5, same loanCount 2 -> tie-break by normalized title ("alpha" before "beta"), then id
        Book tieBeta = book(
                "book-z", "Beta Code", "Other", "Programming", List.of("clean"), 2, false, BASE);
        Book tieAlpha2 = book(
                "book-y", "Alpha Code", "Other", "Programming", List.of("clean"), 2, false, BASE);
        Book tieAlpha1 = book(
                "book-x", "Alpha Code", "Other", "Programming", List.of("clean"), 2, false, BASE);
        // Excluded extra Programming book with lower score (5, 0 loans)
        Book lowerSixth = book(
                "book-6", "Zeta Code", "Other", "Programming", List.of("misc"), 2, false, BASE);

        List<Book> allBooks = List.of(
                pastBorrowed, pastBorrowed2, tieBeta, tieAlpha2, tieAlpha1, catTagPop, topMatch, lowerSixth);

        List<Loan> allLoans = List.of(
                returnedLoan("l1", "stu-1", "book-past", 20),
                returnedLoan("l2", "stu-1", "book-past-2", 15),
                returnedLoan("l3", "stu-2", "book-a", 12),
                returnedLoan("l4", "stu-2", "book-b", 10),
                returnedLoan("l5", "stu-2", "book-x", 9),
                returnedLoan("l6", "stu-3", "book-x", 8),
                returnedLoan("l7", "stu-2", "book-y", 7),
                returnedLoan("l8", "stu-3", "book-y", 6),
                returnedLoan("l9", "stu-2", "book-z", 5),
                returnedLoan("l10", "stu-3", "book-z", 4));

        when(userRepository.findById("stu-1")).thenReturn(Optional.of(student));
        when(bookRepository.findAll()).thenReturn(allBooks);
        when(loanRepository.findAll()).thenReturn(allLoans);

        List<Recommendation> recs = recommendationService.recommendForStudent("stu-1");

        assertEquals(5, recs.size());
        assertEquals("book-a", recs.get(0).book().id());
        assertEquals(11, recs.get(0).score());
        assertTrue(recs.get(0).reasons().stream().anyMatch(r -> r.contains("Programming")));
        assertTrue(recs.get(0).reasons().stream().anyMatch(r -> r.contains("Joshua Bloch")));
        assertTrue(recs.get(0).reasons().stream().anyMatch(r -> r.toLowerCase().contains("java")));
        assertTrue(recs.get(0).reasons().stream().anyMatch(r -> r.contains("Popular")));

        assertEquals("book-b", recs.get(1).book().id());
        assertEquals(8, recs.get(1).score());

        // Tie between score=5, loanCount=2: Alpha Code (book-x) -> Alpha Code (book-y) -> Beta Code (book-z)
        assertEquals("book-x", recs.get(2).book().id());
        assertEquals("book-y", recs.get(3).book().id());
        assertEquals("book-z", recs.get(4).book().id());

        // Batch loading only
        verify(bookRepository, times(1)).findAll();
        verify(loanRepository, times(1)).findAll();
    }

    @Test
    void excludesArchivedUnavailableAndBorrowedBooksWhileProfilingArchivedHistory() {
        User student = User.createStudent(
                "stu-1", "s@example.test", "Student", "hash", "CS", "STU-01", List.of(), BASE);

        Book archivedHistory = book(
                "book-arch-hist", "Old Compilers", "R. Iyer", "Computer Science", List.of("compilers"), 1, true, BASE);
        Book archivedHistory2 = book(
                "book-arch-hist-2", "Legacy Parsers", "R. Iyer", "Computer Science", List.of("parsing"), 1, true, BASE);
        Book activeBorrowed = book(
                "book-active", "Linear Algebra", "Sheldon Axler", "Mathematics", List.of("vectors"), 2, false, BASE);
        Book unavailable = book(
                "book-zero", "Compilers Zero", "R. Iyer", "Computer Science", List.of("compilers"), 0, false, BASE);
        Book archivedCandidate = book(
                "book-arch-cand", "Compilers Archived", "R. Iyer", "Computer Science", List.of("compilers"), 2, true, BASE);
        Book eligibleMatch = book(
                "book-ok", "Modern Compilers", "R. Iyer", "Computer Science", List.of("compilers"), 2, false, BASE);

        when(userRepository.findById("stu-1")).thenReturn(Optional.of(student));
        when(bookRepository.findAll()).thenReturn(List.of(
                archivedHistory, archivedHistory2, activeBorrowed, unavailable, archivedCandidate, eligibleMatch));
        when(loanRepository.findAll()).thenReturn(List.of(
                returnedLoan("l1", "stu-1", "book-arch-hist", 30),
                returnedLoan("l2", "stu-1", "book-arch-hist-2", 20),
                activeLoan("l3", "stu-1", "book-active", 5),
                returnedLoan("l4", "stu-2", "book-ok", 10)));

        List<Recommendation> recs = recommendationService.recommendForStudent("stu-1");

        // Only 1 eligible book remains; do not pad with unavailable/archived/borrowed
        assertEquals(1, recs.size());
        assertEquals("book-ok", recs.get(0).book().id());
        assertEquals(11, recs.get(0).score()); // +5 CS +3 R. Iyer +2 compilers +1 top10 popular
        assertFalse(recs.stream().anyMatch(r -> r.book().archived()));
    }

    @Test
    void personalizedFallbackUsesTruthfulReasonsAndEmptyCatalogueReturnsEmptyList() {
        User student = User.createStudent(
                "stu-1", "s@example.test", "Student", "hash", "History", "STU-01", List.of("History"), BASE);

        Book nonMatchingPopular = book(
                "book-pop", "Calculus", "Iyengar", "Mathematics", List.of("math"), 3, false, BASE);
        Book nonMatchingNew = book(
                "book-new", "Optics", "Venkat", "Science", List.of("physics"), 3, false, BASE.plusSeconds(60));

        when(userRepository.findById("stu-1")).thenReturn(Optional.of(student));
        when(bookRepository.findAll()).thenReturn(List.of(nonMatchingPopular, nonMatchingNew));
        when(loanRepository.findAll()).thenReturn(List.of(returnedLoan("l1", "stu-2", "book-pop", 10)));

        List<Recommendation> recs = recommendationService.recommendForStudent("stu-1");
        assertEquals(2, recs.size());
        assertEquals("book-pop", recs.get(0).book().id());
        assertEquals(1, recs.get(0).score());
        assertEquals(List.of("Popular in the library"), recs.get(0).reasons());

        assertEquals("book-new", recs.get(1).book().id());
        assertEquals(0, recs.get(1).score());
        assertEquals(List.of("Available on shelf in Science"), recs.get(1).reasons());

        // Empty catalogue
        when(bookRepository.findAll()).thenReturn(List.of());
        assertTrue(recommendationService.recommendForStudent("stu-1").isEmpty());
    }

    @Test
    void coldStartUsesPopularThenNewestWhenNoGlobalLoansExistAndRejectsLibrarian() {
        User coldStudent = User.createStudent(
                "stu-cold", "cold@example.test", "Aditya", "hash", "ME", "STU-12", List.of(), BASE);
        User librarian = User.createLibrarian(
                "lib-1", "lib@example.test", "Meera", "hash", "Central", BASE);

        Book older = book("book-1", "Older Title", "Author A", "Science", List.of("sci"), 2, false, BASE);
        Book newer = book("book-2", "Newer Title", "Author B", "Science", List.of("sci"), 2, false, BASE.plusSeconds(3600));
        Book mostBorrowed = book("book-3", "Popular Title", "Author C", "History", List.of("hist"), 2, false, BASE);

        when(userRepository.findById("stu-cold")).thenReturn(Optional.of(coldStudent));
        when(userRepository.findById("lib-1")).thenReturn(Optional.of(librarian));
        when(bookRepository.findAll()).thenReturn(List.of(older, newer, mostBorrowed));
        when(loanRepository.findAll()).thenReturn(List.of(
                returnedLoan("l1", "stu-2", "book-3", 12),
                returnedLoan("l2", "stu-3", "book-3", 8),
                returnedLoan("l3", "stu-2", "book-1", 5)));

        List<Recommendation> popularFirst = recommendationService.recommendForStudent("stu-cold");
        assertEquals(List.of("book-3", "book-1", "book-2"),
                popularFirst.stream().map(r -> r.book().id()).toList());
        assertTrue(popularFirst.get(0).reasons().get(0).contains("2 total loans"));
        assertTrue(popularFirst.get(2).reasons().get(0).contains("recently added"));

        // No global loans -> newest available first
        when(loanRepository.findAll()).thenReturn(List.of());
        List<Recommendation> newestFirst = recommendationService.recommendForStudent("stu-cold");
        assertEquals("book-2", newestFirst.get(0).book().id());
        assertEquals(0, newestFirst.get(0).score());

        ConflictException roleConflict = assertThrows(
                ConflictException.class, () -> recommendationService.recommendForStudent("lib-1"));
        assertEquals("ROLE_CONFLICT", roleConflict.getCode());
    }

    @Test
    void doesNotDoubleCountMultipleMatchingTagsAndTreatsBlankPreferencesAsColdStart() {
        User multiTagStudent = User.createStudent(
                "stu-tags", "tags@example.test", "Reader", "hash", "CS", "STU-T1", List.of("Mathematics"), BASE);
        User blankPrefStudent = User.createStudent(
                "stu-blank", "blank@example.test", "Blank", "hash", "CS", "STU-B1", List.of("  ", ""), BASE);

        // Two prior books with tied category frequencies (Mathematics vs Science) and multiple tags
        Book histSci = book("h-1", "Physics 101", "Author A", "Science", List.of("optics", "waves"), 2, false, BASE);
        Book histMath = book("h-2", "Algebra 101", "Author B", "Mathematics", List.of("algebra", "matrix"), 2, false, BASE);

        // Candidate matches tied top category Mathematics (alphabetically before Science -> +5),
        // also in preferredCategories (still +5 once, NOT +10), matches TWO tags (+2 once, NOT +4), 0 global loans (+0) = 7
        Book candidateMultiTag = book(
                "cand-1", "Linear Matrix", "Author C", "Mathematics", List.of("algebra", "matrix"), 2, false, BASE);
        // Science book loses category tie to Mathematics -> 0 + 2 tags (once) = 2
        Book candidateScience = book(
                "cand-2", "Wave Optics", "Author D", "Science", List.of("optics", "waves"), 2, false, BASE);

        when(userRepository.findById("stu-tags")).thenReturn(Optional.of(multiTagStudent));
        when(userRepository.findById("stu-blank")).thenReturn(Optional.of(blankPrefStudent));
        when(bookRepository.findAll()).thenReturn(List.of(histSci, histMath, candidateMultiTag, candidateScience));
        when(loanRepository.findAll()).thenReturn(List.of(
                returnedLoan("l-sci", "stu-tags", "h-1", 10),
                returnedLoan("l-math", "stu-tags", "h-2", 9)));

        List<Recommendation> taggedRecs = recommendationService.recommendForStudent("stu-tags");
        assertEquals(2, taggedRecs.size());
        assertEquals("cand-1", taggedRecs.get(0).book().id());
        assertEquals(7, taggedRecs.get(0).score());
        assertEquals("cand-2", taggedRecs.get(1).book().id());
        assertEquals(2, taggedRecs.get(1).score());

        // Blank-only preferredCategories with zero loans triggers PopularBookRecommendation cold start
        List<Recommendation> blankColdRecs = recommendationService.recommendForStudent("stu-blank");
        assertEquals(4, blankColdRecs.size());
        assertEquals(1, blankColdRecs.get(0).score()); // Hist books have 1 global loan each
        assertTrue(blankColdRecs.get(0).reasons().get(0).contains("1 total loan"));
    }

    private static Book book(
            String id,
            String title,
            String author,
            String category,
            List<String> tags,
            int availableCopies,
            boolean archived,
            Instant createdAt) {
        return new Book(
                id,
                title,
                author,
                null,
                category,
                tags,
                "Sample description for " + title,
                null,
                new ShelfLocation("1", "R-01", "A"),
                Math.max(availableCopies, 2),
                availableCopies,
                archived,
                createdAt,
                createdAt);
    }

    private static Loan returnedLoan(String id, String studentId, String bookId, int daysAgo) {
        LocalDate issue = LocalDate.of(2026, 12, 16).minusDays(daysAgo);
        LocalDate due = issue.plusDays(14);
        return new Loan(
                id,
                studentId,
                bookId,
                issue,
                due,
                issue.plusDays(5),
                LoanStatus.RETURNED,
                0,
                0L,
                true,
                null,
                null,
                "lib-1",
                "lib-1",
                BASE.minusSeconds(daysAgo * 86400L));
    }

    private static Loan activeLoan(String id, String studentId, String bookId, int daysAgo) {
        LocalDate issue = LocalDate.of(2026, 12, 16).minusDays(daysAgo);
        return Loan.issue(
                id,
                studentId,
                bookId,
                issue,
                issue.plusDays(14),
                "lib-1",
                BASE.minusSeconds(daysAgo * 86400L));
    }
}
