package com.libra.service;

import com.libra.dto.CreateStudentRequest;
import com.libra.dto.PageResponse;
import com.libra.dto.UpdatePreferencesRequest;
import com.libra.dto.UpdateStudentRequest;
import com.libra.dto.UserSummary;
import com.libra.exception.ConflictException;
import com.libra.exception.ResourceNotFoundException;
import com.libra.exception.ValidationException;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import com.libra.security.PasswordPolicy;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Manages librarian-administered student accounts and profile updates.
 */
@Service
public class MemberService {

    private static final int MAX_QUERY_LENGTH = 100;

    private final UserRepository userRepository;
    private final MongoTemplate mongoTemplate;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public MemberService(
            UserRepository userRepository,
            MongoTemplate mongoTemplate,
            PasswordEncoder passwordEncoder,
            Clock clock) {
        this.userRepository = userRepository;
        this.mongoTemplate = mongoTemplate;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public PageResponse<UserSummary> listStudents(String q, int page, int size) {
        PaginationSupport.validatePageRequest(page, size);
        String normalizedQuery = normalizeQuery(q);

        List<Criteria> criteria = new ArrayList<>();
        criteria.add(Criteria.where("role").is(Role.STUDENT));

        if (normalizedQuery != null) {
            String quoted = Pattern.quote(normalizedQuery);
            criteria.add(new Criteria().orOperator(
                    Criteria.where("name").regex(quoted, "i"),
                    Criteria.where("email").regex(quoted, "i"),
                    Criteria.where("studentCode").regex(quoted, "i"),
                    Criteria.where("department").regex(quoted, "i")));
        }

        Query query = new Query(new Criteria().andOperator(criteria.toArray(Criteria[]::new)));
        List<UserSummary> students = mongoTemplate.find(query, User.class).stream()
                .map(UserSummary::from)
                .sorted(Comparator
                        .comparing((UserSummary u) -> u.name().toLowerCase(Locale.ROOT))
                        .thenComparing(UserSummary::id))
                .toList();

        return PaginationSupport.slice(students, page, size);
    }

    public UserSummary createStudent(CreateStudentRequest request) {
        PasswordPolicy.validate(request.password(), "password");

        String normalizedEmail = User.normalizeEmail(request.email());
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException(
                    "DUPLICATE_EMAIL", "An account with this email already exists.");
        }

        String normalizedCode = request.studentCode().trim().toUpperCase(Locale.ROOT);
        if (userRepository.existsByStudentCode(normalizedCode)) {
            throw new ConflictException(
                    "DUPLICATE_STUDENT_CODE", "A student with this student code already exists.");
        }

        String passwordHash = passwordEncoder.encode(request.password());
        User student = User.createStudent(
                "user-" + UUID.randomUUID(),
                normalizedEmail,
                request.name(),
                passwordHash,
                request.department(),
                normalizedCode,
                request.preferredCategories(),
                Instant.now(clock));

        return UserSummary.from(userRepository.save(student));
    }

    public UserSummary updateStudentProfile(String id, UpdateStudentRequest request) {
        User user = userRepository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student account not found."));
        user.updateStudentProfile(
                request.name(),
                request.department(),
                request.preferredCategories());
        return UserSummary.from(userRepository.save(user));
    }

    public UserSummary updateSelfPreferences(String studentId, UpdatePreferencesRequest request) {
        User user = userRepository
                .findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student account not found."));
        user.updateSelfPreferences(request.preferredCategories(), request.readingGoal());
        return UserSummary.from(userRepository.save(user));
    }

    private static String normalizeQuery(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        String trimmed = q.trim();
        if (trimmed.length() > MAX_QUERY_LENGTH) {
            throw new ValidationException(
                    "Search query must not exceed " + MAX_QUERY_LENGTH + " characters.",
                    Map.of("q", "Search query must not exceed " + MAX_QUERY_LENGTH + " characters."));
        }
        return trimmed;
    }
}
