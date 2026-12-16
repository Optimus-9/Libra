package com.libra.dto;

import com.libra.model.ReservationStatus;
import java.time.Instant;

/**
 * Sanitized reservation DTO with computed FIFO queue position (when {@code WAITING}) and pickup expiry.
 */
public record ReservationResponse(
        String id,
        String studentId,
        String studentName,
        String studentCode,
        String bookId,
        String bookTitle,
        String bookAuthor,
        ReservationStatus status,
        Instant createdAt,
        Instant readyUntil,
        Instant updatedAt,
        Integer waitingPosition) {
}
