package com.libra.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Student request to join the reservation queue for a currently unavailable book title.
 */
public record CreateReservationRequest(
        @NotBlank(message = "Book ID is required.")
        @Size(max = 120, message = "Book ID is too long.")
        String bookId) {
}
