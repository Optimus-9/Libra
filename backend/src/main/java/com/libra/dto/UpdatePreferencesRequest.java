package com.libra.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Student self-service request updating preferred catalogue categories and/or annual completed-loan goal.
 */
public record UpdatePreferencesRequest(
        @Size(max = 10, message = "Preferred categories cannot exceed 10 items.")
        List<String> preferredCategories,
        @Min(value = 1, message = "Reading goal must be at least 1.")
        @Max(value = 100, message = "Reading goal cannot exceed 100.")
        Integer readingGoal) {
}
