package com.libra.service;

import com.libra.dto.ReservationResponse;
import com.libra.model.Book;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import com.libra.model.User;
import com.libra.repository.ReservationRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Maps {@link Reservation} documents to sanitized {@link ReservationResponse} DTOs with
 * dynamically computed FIFO waiting queue positions.
 */
@Component
public class ReservationMapper {

    private final ReservationRepository reservationRepository;

    public ReservationMapper(ReservationRepository reservationRepository) {
        this.reservationRepository = reservationRepository;
    }

    public ReservationResponse toResponse(Reservation reservation, User student, Book book) {
        Integer waitingPosition = computeWaitingPosition(reservation);
        return toResponse(reservation, student, book, waitingPosition);
    }

    public ReservationResponse toResponse(
            Reservation reservation, User student, Book book, Integer waitingPosition) {
        String studentName = student != null ? student.getName() : "Unknown Student";
        String studentCode = student != null ? student.getStudentCode() : null;
        String bookTitle = book != null ? book.getTitle() : "Unknown Title";
        String bookAuthor = book != null ? book.getAuthor() : "Unknown Author";

        return new ReservationResponse(
                reservation.getId(),
                reservation.getStudentId(),
                studentName,
                studentCode,
                reservation.getBookId(),
                bookTitle,
                bookAuthor,
                reservation.getStatus(),
                reservation.getCreatedAt(),
                reservation.getReadyUntil(),
                reservation.getUpdatedAt(),
                waitingPosition);
    }

    public Map<String, Integer> computeWaitingPositions(Iterable<String> bookIds) {
        Map<String, Integer> positions = new HashMap<>();
        for (String bookId : bookIds) {
            if (bookId == null) {
                continue;
            }
            List<Reservation> waiting = reservationRepository
                    .findByBookIdAndStatusOrderByCreatedAtAscIdAsc(
                            bookId, ReservationStatus.WAITING);
            for (int i = 0; i < waiting.size(); i++) {
                positions.put(waiting.get(i).getId(), i + 1);
            }
        }
        return positions;
    }

    private Integer computeWaitingPosition(Reservation reservation) {
        if (reservation.getStatus() != ReservationStatus.WAITING) {
            return null;
        }
        List<Reservation> waiting = reservationRepository
                .findByBookIdAndStatusOrderByCreatedAtAscIdAsc(
                        reservation.getBookId(), ReservationStatus.WAITING);
        for (int i = 0; i < waiting.size(); i++) {
            if (waiting.get(i).getId().equals(reservation.getId())) {
                return i + 1;
            }
        }
        return null;
    }
}
