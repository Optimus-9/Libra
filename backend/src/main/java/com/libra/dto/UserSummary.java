package com.libra.dto;

import com.libra.model.Role;
import com.libra.model.User;
import java.util.List;

/**
 * Public user representation returned by API endpoints; never exposes {@code passwordHash}.
 */
public record UserSummary(
        String id,
        String name,
        String email,
        Role role,
        boolean active,
        String department,
        String studentCode,
        List<String> preferredCategories,
        int readingGoal) {

    public static UserSummary from(User user) {
        return new UserSummary(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getDepartment(),
                user.getStudentCode(),
                user.getPreferredCategories(),
                user.getReadingGoal());
    }
}
