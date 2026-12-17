package com.libra.service;

import com.libra.dto.AdjustStockRequest;
import com.libra.dto.BookResponse;
import com.libra.dto.BookSearchResult;
import com.libra.dto.CatalogueSummaryResponse;
import com.libra.dto.CreateBookRequest;
import com.libra.dto.PageResponse;
import com.libra.dto.UpdateBookRequest;
import com.libra.exception.ConflictException;
import com.libra.exception.ResourceNotFoundException;
import com.libra.exception.ValidationException;
import com.libra.model.Book;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import com.libra.model.Role;
import com.libra.model.ShelfLocation;
import java.util.HashSet;
import java.util.Set;
import com.libra.repository.BookRepository;
import com.libra.search.SearchMatch;
import com.libra.search.SearchService;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Manages book catalogue discovery, metadata updates, controlled stock adjustments, and soft archiving.
 */
@Service
public class BookService {

    private static final int MAX_QUERY_LENGTH = 100;

    private final BookRepository bookRepository;
    private final MongoTemplate mongoTemplate;
    private final CirculationCoordinator circulationCoordinator;
    private final SearchService searchService;
    private final Clock clock;

    public BookService(
            BookRepository bookRepository,
            MongoTemplate mongoTemplate,
            CirculationCoordinator circulationCoordinator,
            SearchService searchService,
            Clock clock) {
        this.bookRepository = bookRepository;
        this.mongoTemplate = mongoTemplate;
        this.circulationCoordinator = circulationCoordinator;
        this.searchService = searchService;
        this.clock = clock;
    }

    public PageResponse<BookSearchResult> listBooks(
            String q,
            String category,
            boolean availableOnly,
            boolean includeArchived,
            int page,
            int size,
            String sort,
            Role callerRole) {
        PaginationSupport.validatePageRequest(page, size);
        String normalizedSort = normalizeSort(sort);
        String normalizedQuery = normalizeQuery(q);
        circulationCoordinator.reconcileExpiredReservationsIfAny();

        Query query = new Query();
        List<Criteria> criteria = new ArrayList<>();

        boolean allowArchived = callerRole == Role.LIBRARIAN && includeArchived;
        if (!allowArchived) {
            criteria.add(Criteria.where("archived").is(false));
        }

        if (category != null && !category.isBlank()) {
            String quotedCategory = "^" + Pattern.quote(category.trim()) + "$";
            criteria.add(Criteria.where("category").regex(quotedCategory, "i"));
        }

        if (availableOnly) {
            criteria.add(Criteria.where("availableCopies").gt(0));
        }

        if (!criteria.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(criteria.toArray(Criteria[]::new)));
        }

        List<Book> filtered = mongoTemplate.find(query, Book.class);
        List<BookSearchResult> results;
        if (normalizedQuery == null) {
            results = filtered.stream()
                    .sorted(buildBookComparator(normalizedSort))
                    .map(book -> new BookSearchResult(BookResponse.from(book), null))
                    .toList();
        } else {
            List<SearchMatch> matches = searchService.search(filtered, normalizedQuery);
            results = sortSearchMatches(matches, normalizedSort).stream()
                    .map(SearchMatch::toSearchResult)
                    .toList();
        }

        return PaginationSupport.slice(results, page, size);
    }

    public List<String> listCategories() {
        List<String> categories = mongoTemplate
                .query(Book.class)
                .distinct("category")
                .matching(Criteria.where("archived").is(false))
                .as(String.class)
                .all();
        return categories.stream()
                .filter(c -> c != null && !c.isBlank())
                .map(String::trim)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    public CatalogueSummaryResponse getCatalogueSummary(Role callerRole) {
        circulationCoordinator.reconcileExpiredReservationsIfAny();
        List<Book> allBooks = mongoTemplate.find(new Query(), Book.class);

        long activeTitles = 0;
        long archivedTitles = 0;
        long totalCopies = 0;
        long availableCopies = 0;
        Set<String> activeBookIds = new HashSet<>();

        for (Book book : allBooks) {
            if (book.isArchived()) {
                archivedTitles++;
            } else {
                activeTitles++;
                totalCopies += book.getTotalCopies();
                availableCopies += book.getAvailableCopies();
                if (book.getId() != null) {
                    activeBookIds.add(book.getId());
                }
            }
        }

        List<Reservation> readyReservations = mongoTemplate.find(
                Query.query(Criteria.where("status").is(ReservationStatus.READY)),
                Reservation.class);
        long heldForCollectionCopies = readyReservations.stream()
                .filter(res -> res.getBookId() != null && activeBookIds.contains(res.getBookId()))
                .count();
        long onLoanCopies = Math.max(0L, totalCopies - availableCopies - heldForCollectionCopies);

        return new CatalogueSummaryResponse(
                activeTitles,
                callerRole == Role.LIBRARIAN ? archivedTitles : null,
                totalCopies,
                availableCopies,
                onLoanCopies,
                heldForCollectionCopies);
    }

    public BookResponse getBookById(String id, Role callerRole) {
        circulationCoordinator.reconcileExpiredReservationsIfAny();
        Book book = bookRepository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        if (book.isArchived() && callerRole != Role.LIBRARIAN) {
            throw new ResourceNotFoundException("Book not found.");
        }
        return BookResponse.from(book);
    }

    public BookResponse createBook(CreateBookRequest request) {
        String normalizedIsbn = Book.normalizeOptionalIsbn(request.isbn());
        if (normalizedIsbn != null && bookRepository.existsByIsbn(normalizedIsbn)) {
            throw new ConflictException(
                    "DUPLICATE_ISBN", "A book with this ISBN already exists in the catalogue.");
        }

        Instant now = Instant.now(clock);
        Book book = Book.create(
                "book-" + UUID.randomUUID(),
                request.title(),
                request.author(),
                normalizedIsbn,
                request.category(),
                request.tags(),
                request.description(),
                request.coverUrl(),
                new ShelfLocation(request.floor(), request.rack(), request.shelf()),
                request.totalCopies(),
                now);
        return BookResponse.from(bookRepository.save(book));
    }

    public BookResponse updateBookMetadata(String id, UpdateBookRequest request) {
        Book book = bookRepository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));

        String normalizedIsbn = Book.normalizeOptionalIsbn(request.isbn());
        if (normalizedIsbn != null && bookRepository.existsByIsbnAndIdNot(normalizedIsbn, id)) {
            throw new ConflictException(
                    "DUPLICATE_ISBN", "Another book with this ISBN already exists in the catalogue.");
        }

        book.updateMetadata(
                request.title(),
                request.author(),
                normalizedIsbn,
                request.category(),
                request.tags(),
                request.description(),
                request.coverUrl(),
                new ShelfLocation(request.floor(), request.rack(), request.shelf()),
                Instant.now(clock));

        return BookResponse.from(bookRepository.save(book));
    }

    public BookResponse adjustStock(String id, AdjustStockRequest request) {
        return circulationCoordinator.adjustBookStock(id, request.totalCopies());
    }

    public void archiveBook(String id) {
        circulationCoordinator.archiveBook(id);
    }

    private static Comparator<Book> buildBookComparator(String sort) {
        Comparator<Book> byTitle = Comparator
                .comparing((Book book) -> book.getTitle().trim().toLowerCase(Locale.ROOT))
                .thenComparing(Book::getId);

        if ("newest".equals(sort)) {
            return Comparator
                    .comparing(Book::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(Comparator.comparing(Book::getId).reversed())
                    .thenComparing(byTitle);
        }
        return byTitle;
    }

    private static List<SearchMatch> sortSearchMatches(List<SearchMatch> matches, String sort) {
        Comparator<SearchMatch> byTitle = Comparator
                .comparing((SearchMatch m) -> m.book().getTitle().trim().toLowerCase(Locale.ROOT))
                .thenComparing(m -> m.book().getId());

        return switch (sort) {
            case "relevance" -> matches; // already sorted by SearchService.RELEVANCE_COMPARATOR
            case "newest" -> matches.stream()
                    .sorted(Comparator
                            .comparing(
                                    (SearchMatch m) -> m.book().getCreatedAt(),
                                    Comparator.nullsLast(Comparator.reverseOrder()))
                            .thenComparing(
                                    Comparator.comparing((SearchMatch m) -> m.book().getId()).reversed())
                            .thenComparing(byTitle))
                    .toList();
            default -> matches.stream().sorted(byTitle).toList();
        };
    }

    private static String normalizeSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return "title";
        }
        String normalized = sort.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "title", "newest", "relevance" -> normalized;
            default -> throw new ValidationException(
                    "Invalid sort parameter. Allowed values: title, newest, relevance.",
                    Map.of("sort", "Allowed values: title, newest, relevance."));
        };
    }

    private static String normalizeQuery(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        String trimmed = q.trim();
        if (trimmed.length() > MAX_QUERY_LENGTH) {
            throw new ValidationException(
                    "Search query must not exceed " + MAX_QUERY_LENGTH + " characters.",
                    Map.of("q", "Search query must not exceed " + MAX_QUERY_LENGTH + " characters."));
        }
        return trimmed;
    }
}
