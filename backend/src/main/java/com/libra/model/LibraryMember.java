package com.libra.model;

import java.util.List;
import java.util.Objects;

/**
 * Abstract base domain class representing a library member.
 * Subclasses ({@link Student} and {@link Librarian}) define role-specific borrowing and management capabilities.
 */
public abstract class LibraryMember {

    private final String id;
    private final String name;
    private final String email;
    private final boolean active;
    private final String department;
    private final String studentCode;
    private final List<String> preferredCategories;

    protected LibraryMember(
            String id,
            String name,
            String email,
            boolean active,
            String department,
            String studentCode,
            List<String> preferredCategories) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.name = Objects.requireNonNull(name, "name must not be null");
        this.email = Objects.requireNonNull(email, "email must not be null");
        this.active = active;
        this.department = department;
        this.studentCode = studentCode;
        this.preferredCategories = preferredCategories == null ? List.of() : List.copyOf(preferredCategories);
    }

    public abstract Role getRole();

    public abstract boolean canBorrow();

    public abstract int getMaxActiveLoans();

    public abstract boolean canManageInventory();

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public boolean isActive() {
        return active;
    }

    public String getDepartment() {
        return department;
    }

    public String getStudentCode() {
        return studentCode;
    }

    public List<String> getPreferredCategories() {
        return preferredCategories;
    }
}
