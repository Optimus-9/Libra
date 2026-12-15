package com.libra.model;

import java.util.List;

/**
 * Student library member subject to active status and borrowing limits.
 */
public final class Student extends LibraryMember {

    public static final int MAX_ACTIVE_LOANS = 3;

    public Student(
            String id,
            String name,
            String email,
            boolean active,
            String department,
            String studentCode,
            List<String> preferredCategories) {
        super(id, name, email, active, department, studentCode, preferredCategories);
    }

    @Override
    public Role getRole() {
        return Role.STUDENT;
    }

    @Override
    public boolean canBorrow() {
        return isActive();
    }

    @Override
    public int getMaxActiveLoans() {
        return MAX_ACTIVE_LOANS;
    }

    @Override
    public boolean canManageInventory() {
        return false;
    }

    public boolean canBorrowMore(int currentActiveLoans) {
        return canBorrow() && currentActiveLoans >= 0 && currentActiveLoans < MAX_ACTIVE_LOANS;
    }
}
