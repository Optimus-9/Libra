package com.libra.service;

import com.libra.dto.PageResponse;
import com.libra.exception.ValidationException;
import java.util.List;
import java.util.Map;

/**
 * Shared pagination validation and slicing helper for catalogue and member queries.
 */
public final class PaginationSupport {

    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 50;

    private PaginationSupport() {
    }

    public static void validatePageRequest(int page, int size) {
        if (page < 0) {
            throw new ValidationException(
                    "Page index must be zero or greater.",
                    Map.of("page", "Page index must be zero or greater."));
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new ValidationException(
                    "Page size must be between 1 and " + MAX_SIZE + ".",
                    Map.of("size", "Page size must be between 1 and " + MAX_SIZE + "."));
        }
    }

    public static <T> PageResponse<T> slice(List<T> allItems, int page, int size) {
        validatePageRequest(page, size);
        long totalItems = allItems.size();
        int totalPages = totalItems == 0 ? 0 : (int) Math.ceil((double) totalItems / size);
        int fromIndex = Math.min(page * size, allItems.size());
        int toIndex = Math.min(fromIndex + size, allItems.size());
        List<T> pageItems = allItems.subList(fromIndex, toIndex);
        return new PageResponse<>(pageItems, page, size, totalItems, totalPages);
    }
}
