package com.libra.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Request body for updating editable student profile metadata only.
 */
public record UpdateStudentRequest(
        @NotBlank(message = "Name is required.")
        @Size(max = 120, message = "Name must not exceed 120 characters.")
        String name,

        @Size(max = 100, message = "Department must not exceed 100 characters.")
        String department,

        @Size(max = 10, message = "Preferred categories cannot exceed 10 items.")
        List<@Size(max = 60, message = "Category name must not exceed 60 characters.") String> preferredCategories) {
}
