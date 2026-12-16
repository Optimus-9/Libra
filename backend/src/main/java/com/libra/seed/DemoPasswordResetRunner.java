package com.libra.seed;

import com.libra.exception.ResourceNotFoundException;
import com.libra.exception.ValidationException;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import com.libra.security.PasswordPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Local-only CLI runner for updating password hashes of existing demo accounts without
 * deleting, recreating, or altering user IDs, roles, profiles, or related records.
 */
@Component
@Order(3)
@Profile("!prod")
@ConditionalOnProperty(name = "libra.demo-password-reset", havingValue = "true")
public class DemoPasswordResetRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoPasswordResetRunner.class);
    private static final String UNCONFIGURED_MARKER = "unconfigured.invalid";

    private final UserRepository userRepository;
    private final MongoTemplate mongoTemplate;
    private final PasswordEncoder passwordEncoder;
    private final String mongoUri;
    private final String librarianEmail;
    private final String studentEmail;
    private final String newLibrarianPassword;
    private final String newStudentPassword;

    public DemoPasswordResetRunner(
            UserRepository userRepository,
            MongoTemplate mongoTemplate,
            PasswordEncoder passwordEncoder,
            @Value("${spring.mongodb.uri:}") String mongoUri,
            @Value("${libra.seed.librarian-email:librarian@example.test}") String librarianEmail,
            @Value("${libra.seed.student-email:student@example.test}") String studentEmail,
            @Value("${libra.reset.librarian-password:}") String newLibrarianPassword,
            @Value("${libra.reset.student-password:}") String newStudentPassword) {
        this.userRepository = userRepository;
        this.mongoTemplate = mongoTemplate;
        this.passwordEncoder = passwordEncoder;
        this.mongoUri = mongoUri;
        this.librarianEmail = librarianEmail;
        this.studentEmail = studentEmail;
        this.newLibrarianPassword = newLibrarianPassword;
        this.newStudentPassword = newStudentPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(mongoUri) || mongoUri.contains(UNCONFIGURED_MARKER)) {
            throw new IllegalStateException("Password reset requires MONGODB_URI to be configured.");
        }

        boolean hasLib = StringUtils.hasText(newLibrarianPassword);
        boolean hasStu = StringUtils.hasText(newStudentPassword);
        if (!hasLib && !hasStu) {
            throw new ValidationException(
                    "Provide at least one password to reset (LIBRA_RESET_LIBRARIAN_PASSWORD or LIBRA_RESET_STUDENT_PASSWORD).");
        }

        if (hasLib) {
            PasswordPolicy.validate(newLibrarianPassword, "LIBRA_RESET_LIBRARIAN_PASSWORD");
        }
        if (hasStu) {
            PasswordPolicy.validate(newStudentPassword, "LIBRA_RESET_STUDENT_PASSWORD");
        }

        int updated = 0;
        if (hasLib) {
            updateExistingAccountPassword(librarianEmail, newLibrarianPassword);
            updated++;
        }
        if (hasStu) {
            updateExistingAccountPassword(studentEmail, newStudentPassword);
            updated++;
        }

        log.info("Demo password reset utility complete: updated {} existing account(s).", updated);
    }

    private void updateExistingAccountPassword(String rawEmail, String rawPassword) {
        String normalizedEmail = User.normalizeEmail(rawEmail);
        User existing = userRepository
                .findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Existing demo account not found for email: " + normalizedEmail));

        String encoded = passwordEncoder.encode(rawPassword);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(existing.getId())),
                Update.update("passwordHash", encoded),
                User.class);

        log.info("Updated passwordHash for existing account id={} (role={}).", existing.getId(), existing.getRole());
    }
}
