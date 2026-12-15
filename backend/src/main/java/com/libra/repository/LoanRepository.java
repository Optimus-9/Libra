package com.libra.repository;

import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Spring Data MongoDB repository for {@link Loan} documents.
 */
public interface LoanRepository extends MongoRepository<Loan, String> {

    long countByStudentIdAndStatus(String studentId, LoanStatus status);

    long countByBookIdAndStatus(String bookId, LoanStatus status);

    boolean existsByStudentIdAndBookIdAndStatus(String studentId, String bookId, LoanStatus status);

    List<Loan> findByStudentIdOrderByIssueDateDescCreatedAtDesc(String studentId);

    List<Loan> findByStudentIdAndStatusOrderByIssueDateDescCreatedAtDesc(
            String studentId, LoanStatus status);

    List<Loan> findByStatus(LoanStatus status);
}
