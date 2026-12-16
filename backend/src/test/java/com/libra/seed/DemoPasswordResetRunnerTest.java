package com.libra.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.libra.exception.ResourceNotFoundException;
import com.libra.exception.ValidationException;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class DemoPasswordResetRunnerTest {

    private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");
    private static final String VALID_URI = "mongodb+srv://user:pass@libracluster.example.mongodb.net/libra_db";

    @Test
    void updatesOnlyPasswordHashForExistingDemoAccounts() {
        UserRepository userRepo = mock(UserRepository.class);
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        PasswordEncoder encoder = new BCryptPasswordEncoder();

        User librarian = User.createLibrarian(
                "user-librarian-001", "librarian@example.test", "Meera Nair", "old-hash-1", "Central", NOW);
        User student = User.createStudent(
                "user-student-001", "student@example.test", "Ananya Verma", "old-hash-2", "CS", "STU-2026-001", List.of("Programming"), NOW);

        when(userRepo.findByEmail("librarian@example.test")).thenReturn(Optional.of(librarian));
        when(userRepo.findByEmail("student@example.test")).thenReturn(Optional.of(student));

        DemoPasswordResetRunner runner = new DemoPasswordResetRunner(
                userRepo,
                mongoTemplate,
                encoder,
                VALID_URI,
                "librarian@example.test",
                "student@example.test",
                "NewLibPass#2026",
                "NewStuPass#2026");

        runner.run(new DefaultApplicationArguments());

        ArgumentCaptor<Update> updateCaptor = ArgumentCaptor.forClass(Update.class);
        verify(mongoTemplate, times(2))
                .updateFirst(any(Query.class), updateCaptor.capture(), eq(User.class));
        verifyNoMoreInteractions(mongoTemplate);

        List<Update> updates = updateCaptor.getAllValues();
        String newLibHash = updates.get(0).getUpdateObject().get("$set", org.bson.Document.class).getString("passwordHash");
        String newStuHash = updates.get(1).getUpdateObject().get("$set", org.bson.Document.class).getString("passwordHash");

        assertTrue(encoder.matches("NewLibPass#2026", newLibHash));
        assertTrue(encoder.matches("NewStuPass#2026", newStuHash));
        assertEquals(1, updates.get(0).getUpdateObject().get("$set", org.bson.Document.class).size());
    }

    @Test
    void rejectsWeakPasswordsAndMissingAccountsWithoutRecreating() {
        UserRepository userRepo = mock(UserRepository.class);
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        PasswordEncoder encoder = new BCryptPasswordEncoder();

        DemoPasswordResetRunner weak = new DemoPasswordResetRunner(
                userRepo, mongoTemplate, encoder, VALID_URI,
                "librarian@example.test", "student@example.test", "short", "");
        assertThrows(ValidationException.class, () -> weak.run(new DefaultApplicationArguments()));

        when(userRepo.findByEmail("librarian@example.test")).thenReturn(Optional.empty());
        DemoPasswordResetRunner missing = new DemoPasswordResetRunner(
                userRepo, mongoTemplate, encoder, VALID_URI,
                "librarian@example.test", "student@example.test", "ValidLongPass#2026", "");
        assertThrows(ResourceNotFoundException.class, () -> missing.run(new DefaultApplicationArguments()));
    }

    @Test
    void passwordResetRunnerBeanIsDisabledUnderProdProfile() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.getEnvironment().setActiveProfiles("prod");
            ctx.getEnvironment()
                    .getPropertySources()
                    .addFirst(new MapPropertySource("test", Map.of("libra.demo-password-reset", "true")));
            ctx.registerBean(UserRepository.class, () -> mock(UserRepository.class));
            ctx.registerBean(MongoTemplate.class, () -> mock(MongoTemplate.class));
            ctx.registerBean(PasswordEncoder.class, () -> new BCryptPasswordEncoder());
            ctx.register(DemoPasswordResetRunner.class);
            ctx.refresh();

            assertEquals(0, ctx.getBeansOfType(DemoPasswordResetRunner.class).size());
        }
    }
}
