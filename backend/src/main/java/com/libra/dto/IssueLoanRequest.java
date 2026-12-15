package com.libra.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for issuing a physical book copy to a student.
 */
public record IssueLoanRequest(
        @NotBlank(message = "Student is required.") String studentId,
        @NotBlank(message = "Book is required.") String bookId) {
}
