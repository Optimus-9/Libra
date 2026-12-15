package com.libra.model;

/**
 * Lifecycle states of a physical book circulation loan.
 * Overdue and due-soon conditions are derived dynamically from {@code dueDate}.
 */
public enum LoanStatus {
    ACTIVE,
    RETURNED
}
