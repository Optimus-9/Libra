package com.libra.dto;

/**
 * Aggregated borrowing demand count for a library book category.
 */
public record CategoryDemandPoint(String category, long count) {
}
