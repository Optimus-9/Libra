package com.libra.dto;

/**
 * All-time borrowing rank entry for top library titles (including historical archived titles).
 */
public record TopBookStat(
        String bookId,
        String title,
        String author,
        String category,
        boolean archived,
        long count) {
}
