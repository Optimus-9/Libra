package com.libra.model;

/**
 * Derived in-app notification category computed dynamically from persisted circulation state.
 */
public enum NotificationType {
    OVERDUE,
    RESERVATION_READY,
    DUE_SOON
}
