package com.libra.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.libra.dto.CreateStudentRequest;
import com.libra.dto.UpdateStudentRequest;
import com.libra.dto.UserSummary;
import com.libra.exception.ConflictException;
import com.libra.exception.ValidationException;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class MemberServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private MemberService memberService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        passwordEncoder = new BCryptPasswordEncoder();
        memberService = new MemberService(
                userRepository, mongoTemplate, passwordEncoder, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createsStudentWithHashedPasswordAndNormalizedFields() {
        CreateStudentRequest request = new CreateStudentRequest(
                "Kavya Iyer",
                "  Kavya.Iyer@Example.Test ",
                "StrongPass#2026",
                "Computer Science",
                "stu-2026-099",
                List.of("Programming", "Mathematics"));

        when(userRepository.existsByEmail("kavya.iyer@example.test")).thenReturn(false);
        when(userRepository.existsByStudentCode("STU-2026-099")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User saved = inv.getArgument(0);
            assertNotEquals("StrongPass#2026", saved.getPasswordHash());
            assertEquals(true, passwordEncoder.matches("StrongPass#2026", saved.getPasswordHash()));
            return saved;
        });

        UserSummary summary = memberService.createStudent(request);
        assertEquals("kavya.iyer@example.test", summary.email());
        assertEquals("STU-2026-099", summary.studentCode());
        assertEquals(Role.STUDENT, summary.role());
    }

    @Test
    void rejectsWeakPasswordAndDuplicateEmailOrCode() {
        CreateStudentRequest weak = new CreateStudentRequest(
                "Name", "a@example.test", "short", "CS", "STU-1", List.of());
        assertThrows(ValidationException.class, () -> memberService.createStudent(weak));

        CreateStudentRequest dupEmail = new CreateStudentRequest(
                "Name", "dup@example.test", "StrongPass#2026", "CS", "STU-1", List.of());
        when(userRepository.existsByEmail("dup@example.test")).thenReturn(true);
        assertThrows(ConflictException.class, () -> memberService.createStudent(dupEmail));
    }

    @Test
    void rejectsUpdatingLibrarianThroughStudentEndpoint() {
        User librarian = User.createLibrarian(
                "lib-1", "lib@example.test", "Lib", "hash", "Central", NOW);
        when(userRepository.findById("lib-1")).thenReturn(Optional.of(librarian));

        assertThrows(
                ConflictException.class,
                () -> memberService.updateStudentProfile(
                        "lib-1",
                        new UpdateStudentRequest("New Name", "Central", List.of())));
    }
}
