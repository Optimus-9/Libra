package com.libra.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Request body for creating a catalogue book (librarian only).
 */
public record CreateBookRequest(
        @NotBlank(message = "Title is required.")
        @Size(max = 200, message = "Title must not exceed 200 characters.")
        String title,

        @NotBlank(message = "Author is required.")
        @Size(max = 150, message = "Author must not exceed 150 characters.")
        String author,

        @Size(max = 32, message = "ISBN must not exceed 32 characters.")
        String isbn,

        @NotBlank(message = "Category is required.")
        @Size(max = 80, message = "Category must not exceed 80 characters.")
        String category,

        @Size(max = 10, message = "A book may have at most 10 tags.")
        List<@Size(max = 40, message = "Each tag must not exceed 40 characters.") String> tags,

        @NotBlank(message = "Description is required.")
        @Size(max = 2000, message = "Description must not exceed 2000 characters.")
        String description,

        @Size(max = 500, message = "Cover URL must not exceed 500 characters.")
        String coverUrl,

        @NotBlank(message = "Floor is required.")
        @Size(max = 20, message = "Floor must not exceed 20 characters.")
        String floor,

        @NotBlank(message = "Rack is required.")
        @Size(max = 30, message = "Rack must not exceed 30 characters.")
        String rack,

        @NotBlank(message = "Shelf is required.")
        @Size(max = 20, message = "Shelf must not exceed 20 characters.")
        String shelf,

        @NotNull(message = "Total copies is required.")
        @Min(value = 0, message = "Total copies must be zero or greater.")
        @Max(value = 1000, message = "Total copies must not exceed 1000.")
        Integer totalCopies) {
}
