package com.libra.model;

import com.libra.exception.ConflictException;
import com.libra.exception.ValidationException;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Persistent FIFO title reservation tracking queue entry creation, 48-hour pickup hold window,
 * fulfillment, cancellation, and expiration.
 */
@Document(collection = "reservations")
public class Reservation {

    public static final long PICKUP_WINDOW_HOURS = 48L;
    public static final Duration PICKUP_WINDOW = Duration.ofHours(PICKUP_WINDOW_HOURS);

    @Id
    private String id;
    private String studentId;
    private String bookId;
    private ReservationStatus status;
    private Instant createdAt;
    private Instant readyUntil;
    private Instant updatedAt;

    protected Reservation() {
    }

    public Reservation(
            String id,
            String studentId,
            String bookId,
            ReservationStatus status,
            Instant createdAt,
            Instant readyUntil,
            Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.studentId = requireNonBlank(studentId, "Student ID");
        this.bookId = requireNonBlank(bookId, "Book ID");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.readyUntil = readyUntil;
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static Reservation createWaiting(
            String id, String studentId, String bookId, Instant now) {
        return new Reservation(id, studentId, bookId, ReservationStatus.WAITING, now, null, now);
    }

    public boolean isActive() {
        return status.isActive();
    }

    public boolean isExpiredAt(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return status == ReservationStatus.READY
                && readyUntil != null
                && !now.isBefore(readyUntil);
    }

    public void markReady(Instant pickupDeadline, Instant now) {
        if (this.status != ReservationStatus.WAITING) {
            throw new ConflictException(
                    "RESERVATION_CONFLICT",
                    "Only WAITING reservations can transition to READY.");
        }
        this.status = ReservationStatus.READY;
        this.readyUntil = Objects.requireNonNull(pickupDeadline, "pickupDeadline must not be null");
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void markFulfilled(Instant now) {
        if (this.status != ReservationStatus.READY) {
            throw new ConflictException(
                    "RESERVATION_CONFLICT",
                    "Only READY reservations can be fulfilled on loan issue.");
        }
        this.status = ReservationStatus.FULFILLED;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void cancel(Instant now) {
        if (!this.status.isActive()) {
            throw new ConflictException(
                    "RESERVATION_CONFLICT",
                    "Only active WAITING or READY reservations can be cancelled.");
        }
        this.status = ReservationStatus.CANCELLED;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void expire(Instant now) {
        if (this.status != ReservationStatus.READY) {
            throw new ConflictException(
                    "RESERVATION_CONFLICT",
                    "Only READY reservations can expire.");
        }
        this.status = ReservationStatus.EXPIRED;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    private static String requireNonBlank(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + " is required.");
        }
        return value.trim();
    }

    public String getId() {
        return id;
    }

    public String getStudentId() {
        return studentId;
    }

    public String getBookId() {
        return bookId;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReadyUntil() {
        return readyUntil;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
