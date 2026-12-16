package com.libra.config;

import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import com.libra.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.schema.JsonSchemaObject;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Explicitly initializes required MongoDB indexes before seed data or circulation runs.
 */
@Component
@Order(1)
public class MongoIndexInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MongoIndexInitializer.class);
    private static final String UNCONFIGURED_MARKER = "unconfigured.invalid";

    private final MongoTemplate mongoTemplate;
    private final String mongoUri;
    private final boolean seedEnabled;

    public MongoIndexInitializer(
            MongoTemplate mongoTemplate,
            @Value("${spring.mongodb.uri:}") String mongoUri,
            @Value("${libra.seed.enabled:false}") boolean seedEnabled) {
        this.mongoTemplate = mongoTemplate;
        this.mongoUri = mongoUri;
        this.seedEnabled = seedEnabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(mongoUri) || mongoUri.contains(UNCONFIGURED_MARKER)) {
            if (seedEnabled) {
                throw new IllegalStateException(
                        "Cannot initialize MongoDB indexes or seed data: MONGODB_URI is not configured.");
            }
            log.warn("Skipping MongoDB index initialization because MONGODB_URI is not configured.");
            return;
        }

        ensureUserIndexes();
        ensureBookIndexes();
        ensureLoanIndexes();
        ensureReservationIndexes();
        log.info("Verified MongoDB indexes for users, books, loans, and reservations collections.");
    }

    private void ensureUserIndexes() {
        var ops = mongoTemplate.indexOps(User.class);
        ops.createIndex(new Index().on("email", Sort.Direction.ASC).unique().named("email_unique"));
        ops.createIndex(
                new Index()
                        .on("studentCode", Sort.Direction.ASC)
                        .unique()
                        .named("student_code_unique")
                        .partial(
                                PartialIndexFilter.of(
                                        Criteria.where("studentCode").type(JsonSchemaObject.Type.STRING))));
        ops.createIndex(
                new Index()
                        .on("role", Sort.Direction.ASC)
                        .on("name", Sort.Direction.ASC)
                        .named("role_name_idx"));
    }

    private void ensureBookIndexes() {
        var ops = mongoTemplate.indexOps(Book.class);
        ops.createIndex(
                new Index()
                        .on("isbn", Sort.Direction.ASC)
                        .unique()
                        .named("isbn_unique")
                        .partial(
                                PartialIndexFilter.of(
                                        Criteria.where("isbn").type(JsonSchemaObject.Type.STRING))));
        ops.createIndex(
                new Index()
                        .on("archived", Sort.Direction.ASC)
                        .on("category", Sort.Direction.ASC)
                        .on("title", Sort.Direction.ASC)
                        .named("archived_category_title_idx"));
        ops.createIndex(
                new Index()
                        .on("archived", Sort.Direction.ASC)
                        .on("availableCopies", Sort.Direction.ASC)
                        .named("archived_available_idx"));
    }

    private void ensureLoanIndexes() {
        var ops = mongoTemplate.indexOps(Loan.class);
        ops.createIndex(
                new Index()
                        .on("studentId", Sort.Direction.ASC)
                        .on("status", Sort.Direction.ASC)
                        .named("loan_student_status_idx"));
        ops.createIndex(
                new Index()
                        .on("bookId", Sort.Direction.ASC)
                        .on("status", Sort.Direction.ASC)
                        .named("loan_book_status_idx"));
        ops.createIndex(
                new Index()
                        .on("issueDate", Sort.Direction.DESC)
                        .named("loan_issue_date_idx"));
        ops.createIndex(
                new Index()
                        .on("studentId", Sort.Direction.ASC)
                        .on("bookId", Sort.Direction.ASC)
                        .unique()
                        .named("loan_active_unique_idx")
                        .partial(
                                PartialIndexFilter.of(
                                        Criteria.where("status").is(LoanStatus.ACTIVE.name()))));
    }

    private void ensureReservationIndexes() {
        var ops = mongoTemplate.indexOps(Reservation.class);
        ops.createIndex(
                new Index()
                        .on("bookId", Sort.Direction.ASC)
                        .on("status", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.ASC)
                        .on("_id", Sort.Direction.ASC)
                        .named("reservation_book_queue_idx"));
        ops.createIndex(
                new Index()
                        .on("studentId", Sort.Direction.ASC)
                        .on("status", Sort.Direction.ASC)
                        .named("reservation_student_status_idx"));
        ops.createIndex(
                new Index()
                        .on("studentId", Sort.Direction.ASC)
                        .on("bookId", Sort.Direction.ASC)
                        .unique()
                        .named("reservation_active_unique_idx")
                        .partial(
                                PartialIndexFilter.of(
                                        Criteria.where("status")
                                                .in(
                                                        ReservationStatus.WAITING.name(),
                                                        ReservationStatus.READY.name()))));
    }
}
