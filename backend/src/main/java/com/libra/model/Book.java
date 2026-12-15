package com.libra.model;

import com.libra.exception.ConflictException;
import com.libra.exception.ValidationException;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Persistent library book title with encapsulated inventory invariants and composed {@link ShelfLocation}.
 */
@Document(collection = "books")
public class Book {

    public static final int MAX_TOTAL_COPIES = 1000;
    public static final int MAX_TAGS = 10;
    private static final Pattern ISBN_PATTERN = Pattern.compile("^(?:\\d{9}[\\dX]|\\d{13})$");

    @Id
    private String id;
    private String title;
    private String author;
    private String isbn;
    private String category;
    private List<String> tags = new ArrayList<>();
    private String description;
    private String coverUrl;
    private ShelfLocation shelfLocation;
    private int totalCopies;
    private int availableCopies;
    private boolean archived;
    private Instant createdAt;
    private Instant updatedAt;

    protected Book() {
    }

    public Book(
            String id,
            String title,
            String author,
            String isbn,
            String category,
            List<String> tags,
            String description,
            String coverUrl,
            ShelfLocation shelfLocation,
            int totalCopies,
            int availableCopies,
            boolean archived,
            Instant createdAt,
            Instant updatedAt) {
        validateStockBounds(totalCopies, availableCopies);
        this.id = id;
        this.title = requireText(title, "Title");
        this.author = requireText(author, "Author");
        this.isbn = normalizeOptionalIsbn(isbn);
        this.category = requireText(category, "Category");
        this.tags = normalizeTags(tags);
        this.description = requireText(description, "Description");
        this.coverUrl = normalizeOptionalHttpsUrl(coverUrl);
        if (shelfLocation == null) {
            throw new ValidationException("Shelf location is required.");
        }
        this.shelfLocation = shelfLocation;
        this.totalCopies = totalCopies;
        this.availableCopies = availableCopies;
        this.archived = archived;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Book create(
            String id,
            String title,
            String author,
            String isbn,
            String category,
            List<String> tags,
            String description,
            String coverUrl,
            ShelfLocation shelfLocation,
            int totalCopies,
            Instant now) {
        return new Book(
                id,
                title,
                author,
                isbn,
                category,
                tags,
                description,
                coverUrl,
                shelfLocation,
                totalCopies,
                totalCopies,
                false,
                now,
                now);
    }

    public void updateMetadata(
            String title,
            String author,
            String isbn,
            String category,
            List<String> tags,
            String description,
            String coverUrl,
            ShelfLocation shelfLocation,
            Instant now) {
        if (this.archived) {
            throw new ConflictException("BOOK_ARCHIVED", "Archived books cannot be edited.");
        }
        if (shelfLocation == null) {
            throw new ValidationException("Shelf location is required.");
        }
        this.title = requireText(title, "Title");
        this.author = requireText(author, "Author");
        this.isbn = normalizeOptionalIsbn(isbn);
        this.category = requireText(category, "Category");
        this.tags = normalizeTags(tags);
        this.description = requireText(description, "Description");
        this.coverUrl = normalizeOptionalHttpsUrl(coverUrl);
        this.shelfLocation = shelfLocation;
        this.updatedAt = now;
    }

    public void adjustStock(int newTotalCopies, int allocatedCopies, Instant now) {
        if (this.archived) {
            throw new ConflictException("BOOK_ARCHIVED", "Cannot adjust stock for an archived book.");
        }
        if (newTotalCopies < 0 || newTotalCopies > MAX_TOTAL_COPIES) {
            throw new ValidationException(
                    "Total copies must be between 0 and " + MAX_TOTAL_COPIES + ".");
        }
        if (allocatedCopies < 0 || newTotalCopies < allocatedCopies) {
            throw new ConflictException(
                    "STOCK_CONFLICT",
                    "Total copies (" + newTotalCopies + ") cannot be less than allocated copies (" + allocatedCopies + ").");
        }
        this.totalCopies = newTotalCopies;
        this.availableCopies = newTotalCopies - allocatedCopies;
        this.updatedAt = now;
    }

    public void archive(int allocatedCopies, Instant now) {
        if (this.archived) {
            throw new ConflictException("BOOK_ARCHIVED", "Book is already archived.");
        }
        if (allocatedCopies > 0 || this.availableCopies != this.totalCopies) {
            throw new ConflictException(
                    "STOCK_CONFLICT",
                    "Cannot archive a book with active loans or held copies.");
        }
        this.archived = true;
        this.updatedAt = now;
    }

    public void checkoutCopy(Instant now) {
        if (this.archived) {
            throw new ConflictException("BOOK_ARCHIVED", "Archived books cannot be issued.");
        }
        if (this.availableCopies <= 0) {
            throw new ConflictException(
                    "BOOK_UNAVAILABLE", "No unallocated copies are available for this title.");
        }
        this.availableCopies -= 1;
        this.updatedAt = now;
    }

    public void checkinCopy(Instant now) {
        if (this.availableCopies >= this.totalCopies) {
            throw new ConflictException(
                    "STOCK_CONFLICT",
                    "Available copies already match total inventory for this title.");
        }
        this.availableCopies += 1;
        this.updatedAt = now;
    }

    public int getAllocatedCopies() {
        return totalCopies - availableCopies;
    }

    private static void validateStockBounds(int totalCopies, int availableCopies) {
        if (totalCopies < 0 || totalCopies > MAX_TOTAL_COPIES) {
            throw new ValidationException(
                    "Total copies must be between 0 and " + MAX_TOTAL_COPIES + ".");
        }
        if (availableCopies < 0 || availableCopies > totalCopies) {
            throw new ValidationException(
                    "Available copies must be between 0 and total copies.");
        }
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + " is required.");
        }
        return value.trim();
    }

    public static String normalizeOptionalIsbn(String rawIsbn) {
        if (rawIsbn == null || rawIsbn.isBlank()) {
            return null;
        }
        String normalized = rawIsbn.replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);
        if (!ISBN_PATTERN.matcher(normalized).matches()) {
            throw new ValidationException("ISBN must be a valid 10- or 13-character identifier when provided.");
        }
        return normalized;
    }

    public static String normalizeOptionalHttpsUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return null;
        }
        String trimmed = rawUrl.trim();
        try {
            URI parsed = URI.create(trimmed);
            if (!"https".equalsIgnoreCase(parsed.getScheme())
                    || parsed.getHost() == null
                    || parsed.getHost().isBlank()) {
                throw new ValidationException("Cover URL must be a valid HTTPS URL.");
            }
            return trimmed;
        } catch (IllegalArgumentException ex) {
            throw new ValidationException("Cover URL must be a valid HTTPS URL.");
        }
    }

    public static List<String> normalizeTags(List<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            return new ArrayList<>();
        }
        Set<String> cleaned = new LinkedHashSet<>();
        for (String tag : rawTags) {
            if (tag != null && !tag.isBlank()) {
                cleaned.add(tag.trim().toLowerCase(Locale.ROOT));
            }
        }
        if (cleaned.size() > MAX_TAGS) {
            throw new ValidationException("A book may have at most " + MAX_TAGS + " tags.");
        }
        return new ArrayList<>(cleaned);
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getAuthor() {
        return author;
    }

    public String getIsbn() {
        return isbn;
    }

    public String getCategory() {
        return category;
    }

    public List<String> getTags() {
        return List.copyOf(tags);
    }

    public String getDescription() {
        return description;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public ShelfLocation getShelfLocation() {
        return shelfLocation;
    }

    public int getTotalCopies() {
        return totalCopies;
    }

    public int getAvailableCopies() {
        return availableCopies;
    }

    public boolean isArchived() {
        return archived;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
