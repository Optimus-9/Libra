package com.libra.dto;

import com.libra.model.NotificationType;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Derived notification DTO carrying a stable deterministic ID ({@code overdue:<id>},
 * {@code due:<id>}, or {@code ready:<id>}) computed from current loans and reservations.
 */
public record NotificationResponse(
        String id,
        NotificationType type,
        String title,
        String message,
        String relatedId,
        String bookId,
        String bookTitle,
        LocalDate relevantDate,
        Instant timestamp,
        String actionRoute) {
}
