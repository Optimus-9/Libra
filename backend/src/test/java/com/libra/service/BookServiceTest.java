package com.libra.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.libra.dto.AdjustStockRequest;
import com.libra.dto.BookResponse;
import com.libra.dto.BookSearchResult;
import com.libra.dto.CatalogueSummaryResponse;
import com.libra.dto.CreateBookRequest;
import com.libra.dto.PageResponse;
import com.libra.exception.ConflictException;
import com.libra.exception.ResourceNotFoundException;
import com.libra.exception.ValidationException;
import com.libra.model.Book;
import com.libra.model.LoanStatus;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import com.libra.model.Role;
import com.libra.model.ShelfLocation;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.ReservationRepository;
import com.libra.repository.UserRepository;
import com.libra.search.SearchService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

class BookServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");

    private BookRepository bookRepository;
    private LoanRepository loanRepository;
    private MongoTemplate mongoTemplate;
    private BookService bookService;

    @BeforeEach
    void setUp() {
        bookRepository = mock(BookRepository.class);
        loanRepository = mock(LoanRepository.class);
        mongoTemplate = mock(MongoTemplate.class);
        UserRepository userRepository = mock(UserRepository.class);
        Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
        FineCalculator fineCalculator = new FineCalculator(fixedClock);
        ReservationRepository reservationRepository = mock(ReservationRepository.class);
        ReservationAllocationSupport allocationSupport = new ReservationAllocationSupport(
                bookRepository, userRepository, loanRepository, reservationRepository, mongoTemplate, fixedClock);
        LoanTransactionService txService = new LoanTransactionService(
                bookRepository,
                userRepository,
                loanRepository,
                reservationRepository,
                allocationSupport,
                mongoTemplate,
                fineCalculator,
                new LoanMapper(fineCalculator),
                fixedClock);
        ReservationTransactionService resTxService = new ReservationTransactionService(
                reservationRepository,
                bookRepository,
                userRepository,
                loanRepository,
                allocationSupport,
                new ReservationMapper(reservationRepository),
                fixedClock);
        CirculationCoordinator coordinator = new CirculationCoordinator(
                txService, resTxService, allocationSupport);
        bookService = new BookService(
                bookRepository, mongoTemplate, coordinator, new SearchService(), fixedClock);
    }

    @Test
    void listBooksReturnsNullMatchTypeWithoutQueryAndRanksExactPartialAndFuzzyWithQuery() {
        Book exact = Book.create(
                "book-001",
                "Java Concurrency",
                "Brian Goetz",
                "9780321349606",
                "Programming",
                List.of("java", "threads"),
                "Concurrency patterns for JVM applications.",
                null,
                new ShelfLocation("1", "CS-01", "A"),
                4,
                NOW);
        Book partial = Book.create(
                "book-002",
                "Java Concurrency Guide",
                "Elliotte Harold",
                null,
                "Programming",
                List.of("java"),
                "Practical concurrency patterns in Java.",
                null,
                new ShelfLocation("1", "CS-01", "B"),
                2,
                NOW);
        Book fuzzy = Book.create(
                "book-003",
                "Python Programming",
                "A. N. Kulkarni",
                null,
                "Programming",
                List.of("python", "scripting"),
                "Structured guide to Python.",
                null,
                new ShelfLocation("1", "PR-02", "B"),
                4,
                NOW);

        when(mongoTemplate.find(any(Query.class), eq(Book.class))).thenReturn(List.of(partial, fuzzy, exact));

        PageResponse<BookSearchResult> noQuery = bookService.listBooks(
                null, null, false, false, 0, 20, "title", Role.STUDENT);
        assertEquals(3, noQuery.totalItems());
        assertNull(noQuery.items().get(0).matchType());
        assertEquals("Java Concurrency", noQuery.items().get(0).book().title());

        PageResponse<BookSearchResult> withQuery = bookService.listBooks(
                "Java Concurrency", null, false, false, 0, 20, "relevance", Role.STUDENT);
        assertEquals(2, withQuery.totalItems());
        assertEquals("EXACT", withQuery.items().get(0).matchType());
        assertEquals("PARTIAL", withQuery.items().get(1).matchType());

        PageResponse<BookSearchResult> typoQuery = bookService.listBooks(
                "Pythn Programing", "Programming", true, false, 0, 1, "relevance", Role.STUDENT);
        assertEquals(1, typoQuery.totalItems());
        assertEquals("Python Programming", typoQuery.items().get(0).book().title());
        assertEquals("FUZZY", typoQuery.items().get(0).matchType());
    }

    @Test
    void studentCannotViewArchivedBookWhileLibrarianCan() {
        Book archived = new Book(
                "book-999",
                "Legacy Edition",
                "Author",
                null,
                "Computer Science",
                List.of(),
                "Outdated edition kept for historical loan records.",
                null,
                new ShelfLocation("2", "CS-09", "C"),
                1,
                1,
                true,
                NOW,
                NOW);

        when(bookRepository.findById("book-999")).thenReturn(Optional.of(archived));

        assertThrows(
                ResourceNotFoundException.class,
                () -> bookService.getBookById("book-999", Role.STUDENT));

        BookResponse librarianView = bookService.getBookById("book-999", Role.LIBRARIAN);
        assertEquals(true, librarianView.archived());
    }

    @Test
    void rejectsDuplicateIsbnAndStockBelowAllocated() {
        CreateBookRequest request = new CreateBookRequest(
                "Test Title",
                "Test Author",
                "978-0-13-468599-1",
                "Programming",
                List.of("java"),
                "Original description.",
                null,
                "1",
                "R1",
                "S1",
                3);
        when(bookRepository.existsByIsbn("9780134685991")).thenReturn(true);

        assertThrows(ConflictException.class, () -> bookService.createBook(request));

        Book partiallyBorrowed = new Book(
                "book-010",
                "Distributed Systems",
                "Author",
                null,
                "Computer Science",
                List.of(),
                "Core concepts of distributed systems.",
                null,
                new ShelfLocation("1", "CS-04", "B"),
                3,
                1,
                false,
                NOW,
                NOW);
        when(bookRepository.findById("book-010")).thenReturn(Optional.of(partiallyBorrowed));
        when(loanRepository.countByBookIdAndStatus("book-010", LoanStatus.ACTIVE)).thenReturn(2L);

        assertThrows(
                ConflictException.class,
                () -> bookService.adjustStock("book-010", new AdjustStockRequest(1)));
    }

    @Test
    void rejectsInvalidSortAndPaginationBounds() {
        assertThrows(
                ValidationException.class,
                () -> bookService.listBooks(null, null, false, false, 0, 20, "invalid", Role.STUDENT));
        assertThrows(
                ValidationException.class,
                () -> bookService.listBooks(null, null, false, false, -1, 20, "title", Role.STUDENT));
        assertThrows(
                ValidationException.class,
                () -> bookService.listBooks(null, null, false, false, 0, 51, "title", Role.STUDENT));
        assertThrows(
                ValidationException.class,
                () -> bookService.listBooks("a".repeat(101), null, false, false, 0, 20, "relevance", Role.STUDENT));
    }

    @Test
    void searchAppliesPaginationAndNewestSortAfterMatching() {
        Book older = Book.create(
                "book-1",
                "Java Alpha",
                "Author A",
                null,
                "Programming",
                List.of("java"),
                "First Java guide.",
                null,
                new ShelfLocation("1", "R-1", "A"),
                2,
                NOW.minusSeconds(3600));
        Book middle = Book.create(
                "book-2",
                "Java Beta",
                "Author B",
                null,
                "Programming",
                List.of("java"),
                "Second Java guide.",
                null,
                new ShelfLocation("1", "R-1", "B"),
                2,
                NOW.minusSeconds(1800));
        Book newest = Book.create(
                "book-3",
                "Java Gamma",
                "Author C",
                null,
                "Programming",
                List.of("java"),
                "Third Java guide.",
                null,
                new ShelfLocation("1", "R-1", "C"),
                2,
                NOW);
        when(mongoTemplate.find(any(Query.class), eq(Book.class))).thenReturn(List.of(older, middle, newest));

        PageResponse<BookSearchResult> pageTwo = bookService.listBooks(
                "Jvaa", "Programming", true, false, 1, 1, "newest", Role.STUDENT);
        assertEquals(3, pageTwo.totalItems());
        assertEquals(3, pageTwo.totalPages());
        assertEquals(1, pageTwo.items().size());
        assertEquals("book-2", pageTwo.items().get(0).book().id());
        assertEquals("FUZZY", pageTwo.items().get(0).matchType());
    }

    @Test
    void catalogueSummaryDistinguishesCountsAndOmitsArchivedCountForStudents() {
        Book activeBook = new Book(
                "book-1",
                "Effective Java",
                "Joshua Bloch",
                null,
                "Programming",
                List.of("java"),
                "Essential Java patterns.",
                null,
                new ShelfLocation("1", "PR-01", "A"),
                5,
                2,
                false,
                NOW,
                NOW);
        Book archivedBook = new Book(
                "book-2",
                "Retired Guide",
                "Author",
                null,
                "History",
                List.of(),
                "Archived copy.",
                null,
                new ShelfLocation("2", "HS-01", "B"),
                3,
                3,
                true,
                NOW,
                NOW);
        Reservation readyHold = Reservation.createWaiting(
                "res-1", "stu-1", "book-1", NOW);
        readyHold.markReady(NOW.plusSeconds(48 * 3600L), NOW);

        when(mongoTemplate.find(any(Query.class), eq(Book.class)))
                .thenReturn(List.of(activeBook, archivedBook));
        when(mongoTemplate.find(any(Query.class), eq(Reservation.class)))
                .thenReturn(List.of(readyHold));

        CatalogueSummaryResponse studentSummary = bookService.getCatalogueSummary(Role.STUDENT);
        assertEquals(1L, studentSummary.activeTitles());
        assertNull(studentSummary.archivedTitles());
        assertEquals(5L, studentSummary.totalCopies());
        assertEquals(2L, studentSummary.availableCopies());
        assertEquals(1L, studentSummary.heldForCollectionCopies());
        assertEquals(2L, studentSummary.onLoanCopies());

        CatalogueSummaryResponse librarianSummary = bookService.getCatalogueSummary(Role.LIBRARIAN);
        assertEquals(1L, librarianSummary.activeTitles());
        assertEquals(1L, librarianSummary.archivedTitles());
        assertEquals(5L, librarianSummary.totalCopies());
    }
}
