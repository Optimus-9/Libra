package com.libra.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request body for controlled stock total adjustment (librarian only).
 */
public record AdjustStockRequest(
        @NotNull(message = "Total copies is required.")
        @Min(value = 0, message = "Total copies must be zero or greater.")
        @Max(value = 1000, message = "Total copies must not exceed 1000.")
        Integer totalCopies) {
}
