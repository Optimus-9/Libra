package com.libra.model;

import com.libra.exception.ConflictException;
import com.libra.exception.ValidationException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Persistent borrowing record tracking issue, due date, return lifecycle, and assessed fine state.
 */
@Document(collection = "loans")
public class Loan {

    public static final int MAX_RENEWALS = 1;
    public static final int RENEWAL_DAYS = 7;

    @Id
    private String id;
    private String studentId;
    private String bookId;
    private LocalDate issueDate;
    private LocalDate dueDate;
    private LocalDate returnDate;
    private LoanStatus status;
    private int renewalCount;
    private long finalFinePaise;
    private boolean fineSettled;
    private Instant fineSettledAt;
    private String fineSettledBy;
    private String issuedBy;
    private String returnedBy;
    private Instant createdAt;

    protected Loan() {
    }

    public Loan(
            String id,
            String studentId,
            String bookId,
            LocalDate issueDate,
            LocalDate dueDate,
            LocalDate returnDate,
            LoanStatus status,
            int renewalCount,
            long finalFinePaise,
            boolean fineSettled,
            Instant fineSettledAt,
            String fineSettledBy,
            String issuedBy,
            String returnedBy,
            Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.studentId = requireNonBlank(studentId, "Student ID");
        this.bookId = requireNonBlank(bookId, "Book ID");
        this.issueDate = Objects.requireNonNull(issueDate, "issueDate must not be null");
        this.dueDate = Objects.requireNonNull(dueDate, "dueDate must not be null");
        if (dueDate.isBefore(issueDate)) {
            throw new ValidationException("Due date cannot precede issue date.");
        }
        if (finalFinePaise < 0) {
            throw new ValidationException("Fine amount cannot be negative.");
        }
        this.returnDate = returnDate;
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.renewalCount = Math.max(0, renewalCount);
        this.finalFinePaise = finalFinePaise;
        this.fineSettled = fineSettled;
        this.fineSettledAt = fineSettledAt;
        this.fineSettledBy = fineSettledBy;
        this.issuedBy = requireNonBlank(issuedBy, "IssuedBy");
        this.returnedBy = returnedBy;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public static Loan issue(
            String id,
            String studentId,
            String bookId,
            LocalDate issueDate,
            LocalDate dueDate,
            String issuedBy,
            Instant createdAt) {
        return new Loan(
                id,
                studentId,
                bookId,
                issueDate,
                dueDate,
                null,
                LoanStatus.ACTIVE,
                0,
                0L,
                false,
                null,
                null,
                issuedBy,
                null,
                createdAt);
    }

    public void markReturned(LocalDate actualReturnDate, long assessedFinePaise, String librarianId) {
        if (this.status != LoanStatus.ACTIVE) {
            throw new ConflictException(
                    "LOAN_ALREADY_RETURNED", "This loan has already been returned.");
        }
        Objects.requireNonNull(actualReturnDate, "actualReturnDate must not be null");
        if (actualReturnDate.isBefore(this.issueDate)) {
            throw new ValidationException("Return date cannot precede the loan issue date.");
        }
        if (assessedFinePaise < 0) {
            throw new ValidationException("Calculated fine cannot be negative.");
        }
        this.status = LoanStatus.RETURNED;
        this.returnDate = actualReturnDate;
        this.finalFinePaise = assessedFinePaise;
        this.fineSettled = assessedFinePaise == 0L;
        this.returnedBy = requireNonBlank(librarianId, "ReturnedBy");
    }

    public void settleFine(String librarianId, Instant settledAt) {
        if (this.status != LoanStatus.RETURNED) {
            throw new ConflictException(
                    "LOAN_STILL_ACTIVE",
                    "Return the book before settling final overdue fines.");
        }
        if (this.finalFinePaise <= 0L) {
            throw new ConflictException(
                    "NO_FINE_ASSESSED", "This loan has no assessed overdue fine to settle.");
        }
        if (this.fineSettled) {
            throw new ConflictException(
                    "FINE_ALREADY_SETTLED", "The assessed fine for this loan is already settled.");
        }
        this.fineSettled = true;
        this.fineSettledAt = Objects.requireNonNull(settledAt, "settledAt must not be null");
        this.fineSettledBy = requireNonBlank(librarianId, "FineSettledBy");
    }

    public LocalDate renew(LocalDate referenceDate) {
        Objects.requireNonNull(referenceDate, "referenceDate must not be null");
        if (this.status != LoanStatus.ACTIVE) {
            throw new ConflictException(
                    "LOAN_ALREADY_RETURNED", "Only active loans can be renewed.");
        }
        if (this.renewalCount >= MAX_RENEWALS) {
            throw new ConflictException(
                    "RENEWAL_LIMIT_REACHED",
                    "This loan has already used its maximum of " + MAX_RENEWALS + " renewal.");
        }
        if (isOverdueOn(referenceDate)) {
            throw new ConflictException(
                    "LOAN_OVERDUE",
                    "Overdue loans cannot be renewed. Return the volume and settle fines.");
        }
        this.dueDate = this.dueDate.plusDays(RENEWAL_DAYS);
        this.renewalCount += 1;
        return this.dueDate;
    }

    public boolean isOverdueOn(LocalDate referenceDate) {
        Objects.requireNonNull(referenceDate, "referenceDate must not be null");
        return this.status == LoanStatus.ACTIVE && referenceDate.isAfter(this.dueDate);
    }

    public boolean isDueSoonOn(LocalDate referenceDate, int windowDays) {
        Objects.requireNonNull(referenceDate, "referenceDate must not be null");
        if (this.status != LoanStatus.ACTIVE || windowDays < 0) {
            return false;
        }
        return !referenceDate.isAfter(this.dueDate)
                && !this.dueDate.isAfter(referenceDate.plusDays(windowDays));
    }

    private static String requireNonBlank(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + " is required.");
        }
        return value.trim();
    }

    public String getId() {
        return id;
    }

    public String getStudentId() {
        return studentId;
    }

    public String getBookId() {
        return bookId;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public LocalDate getReturnDate() {
        return returnDate;
    }

    public LoanStatus getStatus() {
        return status;
    }

    public int getRenewalCount() {
        return renewalCount;
    }

    public long getFinalFinePaise() {
        return finalFinePaise;
    }

    public boolean isFineSettled() {
        return fineSettled;
    }

    public Instant getFineSettledAt() {
        return fineSettledAt;
    }

    public String getFineSettledBy() {
        return fineSettledBy;
    }

    public String getIssuedBy() {
        return issuedBy;
    }

    public String getReturnedBy() {
        return returnedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
