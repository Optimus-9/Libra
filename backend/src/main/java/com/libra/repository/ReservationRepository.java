package com.libra.repository;

import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Spring Data MongoDB repository for FIFO {@link Reservation} queue documents.
 */
public interface ReservationRepository extends MongoRepository<Reservation, String> {

    List<Reservation> findByBookIdAndStatusOrderByCreatedAtAscIdAsc(
            String bookId, ReservationStatus status);

    List<Reservation> findByBookIdAndStatusInOrderByCreatedAtAscIdAsc(
            String bookId, Collection<ReservationStatus> statuses);

    List<Reservation> findByStudentIdOrderByCreatedAtDescIdDesc(String studentId);

    Optional<Reservation> findByStudentIdAndBookIdAndStatus(
            String studentId, String bookId, ReservationStatus status);

    List<Reservation> findByStatus(ReservationStatus status);

    boolean existsByStudentIdAndBookIdAndStatusIn(
            String studentId, String bookId, Collection<ReservationStatus> statuses);

    long countByBookIdAndStatus(String bookId, ReservationStatus status);

    long countByBookIdAndStatusIn(String bookId, Collection<ReservationStatus> statuses);
}
