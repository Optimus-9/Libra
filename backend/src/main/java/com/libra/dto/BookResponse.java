package com.libra.dto;

import com.libra.model.Book;
import com.libra.model.ShelfLocation;
import java.util.List;

/**
 * Public book DTO with flattened physical shelf coordinates.
 */
public record BookResponse(
        String id,
        String title,
        String author,
        String isbn,
        String category,
        List<String> tags,
        String description,
        String coverUrl,
        String floor,
        String rack,
        String shelf,
        int totalCopies,
        int availableCopies,
        boolean archived) {

    public static BookResponse from(Book book) {
        ShelfLocation loc = book.getShelfLocation();
        return new BookResponse(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getIsbn(),
                book.getCategory(),
                book.getTags(),
                book.getDescription(),
                book.getCoverUrl(),
                loc.getFloor(),
                loc.getRack(),
                loc.getShelf(),
                book.getTotalCopies(),
                book.getAvailableCopies(),
                book.isArchived());
    }
}
