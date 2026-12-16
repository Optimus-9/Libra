package com.libra.model;

/**
 * Lifecycle state of a student reservation request in the FIFO library queue.
 */
public enum ReservationStatus {
    WAITING,
    READY,
    FULFILLED,
    CANCELLED,
    EXPIRED;

    public boolean isActive() {
        return this == WAITING || this == READY;
    }
}
