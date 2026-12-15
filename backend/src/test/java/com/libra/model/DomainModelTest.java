package com.libra.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.libra.exception.ConflictException;
import com.libra.exception.ValidationException;
import com.libra.security.PasswordPolicy;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class DomainModelTest {

    private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");

    @Test
    void studentAndLibrarianImplementPolymorphicCapabilities() {
        User studentUser = User.createStudent(
                "stu-1",
                "  Student@Example.Test ",
                "Aarav Sen",
                "hashed-secret",
                "Computer Science",
                "stu-01",
                List.of("Programming", "Systems"),
                NOW);
        User librarianUser = User.createLibrarian(
                "lib-1",
                "librarian@example.test",
                "Meera Nair",
                "hashed-secret",
                "Central Library",
                NOW);

        LibraryMember studentMember = studentUser.toDomainMember();
        LibraryMember librarianMember = librarianUser.toDomainMember();

        Student student = assertInstanceOf(Student.class, studentMember);
        Librarian librarian = assertInstanceOf(Librarian.class, librarianMember);

        assertEquals("student@example.test", student.getEmail());
        assertEquals("STU-01", student.getStudentCode());
        assertEquals(Role.STUDENT, student.getRole());
        assertTrue(student.canBorrow());
        assertTrue(student.canBorrowMore(2));
        assertFalse(student.canBorrowMore(3));
        assertFalse(student.canManageInventory());

        assertEquals(Role.LIBRARIAN, librarian.getRole());
        assertFalse(librarian.canBorrow());
        assertEquals(0, librarian.getMaxActiveLoans());
        assertTrue(librarian.canManageInventory());
    }

    @Test
    void inactiveStudentCannotBorrow() {
        User inactive = new User(
                "stu-2",
                "inactive@example.test",
                "Inactive Student",
                "hash",
                Role.STUDENT,
                false,
                "Math",
                "STU-02",
                List.of(),
                12,
                NOW);

        LibraryMember member = inactive.toDomainMember();
        assertFalse(member.canBorrow());
    }

    @Test
    void bookEnforcesShelfCompositionStockInvariantsAndNormalization() {
        Book book = Book.create(
                "book-1",
                "Clean Architecture",
                "Robert Martin",
                "978-0-13-449416-6",
                "Programming",
                List.of("Architecture", "OOP", "oop"),
                "Foundational principles of modular software design.",
                "https://covers.openlibrary.org/b/isbn/9780134494166-L.jpg",
                new ShelfLocation("1", "CS-02", "A"),
                5,
                NOW);

        assertEquals("9780134494166", book.getIsbn());
        assertEquals(List.of("architecture", "oop"), book.getTags());
        assertEquals("Floor 1 · Rack CS-02 · Shelf A", book.getShelfLocation().formatCoordinates());

        book.adjustStock(6, 2, NOW.plusSeconds(60));
        assertEquals(6, book.getTotalCopies());
        assertEquals(4, book.getAvailableCopies());

        assertThrows(ConflictException.class, () -> book.adjustStock(1, 2, NOW.plusSeconds(120)));
        assertThrows(ConflictException.class, () -> book.archive(2, NOW.plusSeconds(120)));
    }

    @Test
    void bookValidatesIsbnAndHttpsUrls() {
        assertNull(Book.normalizeOptionalIsbn("   "));
        assertThrows(ValidationException.class, () -> Book.normalizeOptionalIsbn("NOT-AN-ISBN"));
        assertThrows(ValidationException.class, () -> Book.normalizeOptionalHttpsUrl("http://example.com/a.jpg"));
        assertThrows(ValidationException.class, () -> Book.normalizeOptionalHttpsUrl("javascript:alert(1)"));
    }

    @Test
    void passwordPolicyEnforcesMinimumLengthAndUtf8ByteCap() {
        PasswordPolicy.validate("valid-pass-10", "password");
        assertThrows(ValidationException.class, () -> PasswordPolicy.validate("too-short", "password"));
        String over72Bytes = "a".repeat(73);
        assertThrows(ValidationException.class, () -> PasswordPolicy.validate(over72Bytes, "password"));
    }
}
