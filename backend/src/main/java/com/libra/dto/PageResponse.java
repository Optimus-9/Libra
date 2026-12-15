package com.libra.dto;

import java.util.List;

/**
 * Standard paginated list wrapper using zero-based page indices.
 */
public record PageResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalItems,
        int totalPages) {
}
