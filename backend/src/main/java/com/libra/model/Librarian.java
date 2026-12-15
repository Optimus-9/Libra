package com.libra.model;

import java.util.List;

/**
 * Librarian staff member authorized to manage catalogue inventory, members, and circulation.
 */
public final class Librarian extends LibraryMember {

    public Librarian(String id, String name, String email, boolean active, String department) {
        super(id, name, email, active, department, null, List.of());
    }

    @Override
    public Role getRole() {
        return Role.LIBRARIAN;
    }

    @Override
    public boolean canBorrow() {
        return false;
    }

    @Override
    public int getMaxActiveLoans() {
        return 0;
    }

    @Override
    public boolean canManageInventory() {
        return isActive();
    }
}
