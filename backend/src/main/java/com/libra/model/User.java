package com.libra.model;

import com.libra.exception.ConflictException;
import com.libra.exception.ValidationException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Persistent user record mapped into role-specific {@link LibraryMember} domain classes.
 */
@Document(collection = "users")
public class User {

    public static final int DEFAULT_READING_GOAL = 12;
    public static final int MIN_READING_GOAL = 1;
    public static final int MAX_READING_GOAL = 100;

    @Id
    private String id;
    private String email;
    private String name;
    private String passwordHash;
    private Role role;
    private boolean active;
    private String department;
    private String studentCode;
    private List<String> preferredCategories = new ArrayList<>();
    private int readingGoal;
    private Instant createdAt;

    protected User() {
    }

    public User(
            String id,
            String email,
            String name,
            String passwordHash,
            Role role,
            boolean active,
            String department,
            String studentCode,
            List<String> preferredCategories,
            int readingGoal,
            Instant createdAt) {
        this.id = id;
        this.email = normalizeEmail(email);
        this.name = requireText(name, "Name");
        this.passwordHash = requireText(passwordHash, "Password hash");
        if (role == null) {
            throw new ValidationException("Role is required.");
        }
        this.role = role;
        this.active = active;
        this.department = normalizeOptionalText(department);
        this.studentCode = normalizeOptionalCode(studentCode);
        this.preferredCategories = normalizeCategories(preferredCategories);
        this.readingGoal = readingGoal > 0 ? readingGoal : DEFAULT_READING_GOAL;
        this.createdAt = createdAt;
    }

    public static User createStudent(
            String id,
            String email,
            String name,
            String passwordHash,
            String department,
            String studentCode,
            List<String> preferredCategories,
            Instant createdAt) {
        return new User(
                id,
                email,
                name,
                passwordHash,
                Role.STUDENT,
                true,
                department,
                studentCode,
                preferredCategories,
                DEFAULT_READING_GOAL,
                createdAt);
    }

    public static User createLibrarian(
            String id,
            String email,
            String name,
            String passwordHash,
            String department,
            Instant createdAt) {
        return new User(
                id,
                email,
                name,
                passwordHash,
                Role.LIBRARIAN,
                true,
                department,
                null,
                List.of(),
                DEFAULT_READING_GOAL,
                createdAt);
    }

    public LibraryMember toDomainMember() {
        return switch (role) {
            case STUDENT -> new Student(
                    id, name, email, active, department, studentCode, preferredCategories);
            case LIBRARIAN -> new Librarian(id, name, email, active, department);
        };
    }

    public void updateStudentProfile(
            String name,
            String department,
            List<String> preferredCategories) {
        if (this.role != Role.STUDENT) {
            throw new ConflictException("ROLE_CONFLICT", "Only student profiles can be edited here.");
        }
        this.name = requireText(name, "Name");
        this.department = normalizeOptionalText(department);
        this.preferredCategories = normalizeCategories(preferredCategories);
    }

    public void updateSelfPreferences(List<String> preferredCategories, Integer readingGoal) {
        if (this.role != Role.STUDENT) {
            throw new ConflictException(
                    "ROLE_CONFLICT", "Only student accounts have personal reading preferences.");
        }
        if (preferredCategories != null) {
            this.preferredCategories = normalizeCategories(preferredCategories);
        }
        if (readingGoal != null) {
            if (readingGoal < MIN_READING_GOAL || readingGoal > MAX_READING_GOAL) {
                throw new ValidationException(
                        "Annual reading goal must be between "
                                + MIN_READING_GOAL
                                + " and "
                                + MAX_READING_GOAL
                                + ".");
            }
            this.readingGoal = readingGoal;
        }
    }

    public static String normalizeEmail(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new ValidationException("Email is required.");
        }
        return rawEmail.trim().toLowerCase(Locale.ROOT);
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + " is required.");
        }
        return value.trim();
    }

    private static String normalizeOptionalText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String normalizeOptionalCode(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    public static List<String> normalizeCategories(List<String> categories) {
        if (categories == null || categories.isEmpty()) {
            return new ArrayList<>();
        }
        Set<String> cleaned = new LinkedHashSet<>();
        for (String category : categories) {
            if (category != null && !category.isBlank()) {
                cleaned.add(category.trim());
            }
        }
        if (cleaned.size() > 10) {
            throw new ValidationException("Preferred categories cannot exceed 10 items.");
        }
        return new ArrayList<>(cleaned);
    }

    public String getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getName() {
        return name;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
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
        return List.copyOf(preferredCategories);
    }

    public int getReadingGoal() {
        return readingGoal;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
