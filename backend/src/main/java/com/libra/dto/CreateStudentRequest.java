package com.libra.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Request body for creating a student account (librarian only; no public registration).
 */
public record CreateStudentRequest(
        @NotBlank(message = "Name is required.")
        @Size(max = 120, message = "Name must not exceed 120 characters.")
        String name,

        @NotBlank(message = "Email is required.")
        @Email(message = "Provide a valid email address.")
        @Size(max = 160, message = "Email must not exceed 160 characters.")
        String email,

        @NotBlank(message = "Initial password is required.")
        String password,

        @Size(max = 100, message = "Department must not exceed 100 characters.")
        String department,

        @NotBlank(message = "Student code is required.")
        @Size(max = 40, message = "Student code must not exceed 40 characters.")
        String studentCode,

        @Size(max = 10, message = "Preferred categories cannot exceed 10 items.")
        List<@Size(max = 60, message = "Category name must not exceed 60 characters.") String> preferredCategories) {
}
