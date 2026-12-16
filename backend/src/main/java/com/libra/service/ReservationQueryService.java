package com.libra.service;

import com.libra.dto.PageResponse;
import com.libra.dto.ReservationResponse;
import com.libra.exception.ValidationException;
import com.libra.model.Book;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import com.libra.model.User;
import com.libra.repository.BookRepository;
import com.libra.repository.ReservationRepository;
import com.libra.repository.UserRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Read-only reservation queue queries reconciling expired READY holds before returning results.
 */
@Service
public class ReservationQueryService {

    private static final Comparator<Reservation> STUDENT_ORDER = Comparator
            .comparing((Reservation r) -> statusPriority(r.getStatus()))
            .thenComparing(Reservation::getCreatedAt, Comparator.reverseOrder())
            .thenComparing(Reservation::getId, Comparator.reverseOrder());

    private static final Comparator<Reservation> LIBRARIAN_ORDER = Comparator
            .comparing((Reservation r) -> statusPriority(r.getStatus()))
            .thenComparing(Reservation::getCreatedAt)
            .thenComparing(Reservation::getId);

    private final ReservationRepository reservationRepository;
    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final ReservationMapper reservationMapper;
    private final CirculationCoordinator circulationCoordinator;

    public ReservationQueryService(
            ReservationRepository reservationRepository,
            BookRepository bookRepository,
            UserRepository userRepository,
            ReservationMapper reservationMapper,
            CirculationCoordinator circulationCoordinator) {
        this.reservationRepository = reservationRepository;
        this.bookRepository = bookRepository;
        this.userRepository = userRepository;
        this.reservationMapper = reservationMapper;
        this.circulationCoordinator = circulationCoordinator;
    }

    public List<ReservationResponse> listMyReservations(String studentId) {
        circulationCoordinator.reconcileExpiredReservationsIfAny();

        List<Reservation> own = reservationRepository.findByStudentIdOrderByCreatedAtDescIdDesc(studentId);
        if (own.isEmpty()) {
            return List.of();
        }

        User student = userRepository.findById(studentId).orElse(null);
        Map<String, Book> booksById = bookRepository.findAll().stream()
                .collect(Collectors.toMap(Book::getId, Function.identity(), (a, b) -> a));
        Set<String> waitingBookIds = own.stream()
                .filter(r -> r.getStatus() == ReservationStatus.WAITING)
                .map(Reservation::getBookId)
                .collect(Collectors.toSet());
        Map<String, Integer> positions = reservationMapper.computeWaitingPositions(waitingBookIds);

        return own.stream()
                .sorted(STUDENT_ORDER)
                .map(res -> reservationMapper.toResponse(
                        res,
                        student,
                        booksById.get(res.getBookId()),
                        positions.get(res.getId())))
                .toList();
    }

    public PageResponse<ReservationResponse> listReservations(
            String bookId, String statusParam, String q, int page, int size) {
        PaginationSupport.validatePageRequest(page, size);
        ReservationStatus statusFilter = parseOptionalStatus(statusParam);
        circulationCoordinator.reconcileExpiredReservationsIfAny();

        String trimmedBookId = bookId != null && !bookId.isBlank() ? bookId.trim() : null;
        String normalizedQuery = q != null && !q.isBlank() ? q.trim().toLowerCase(Locale.ROOT) : null;

        List<Reservation> all = statusFilter != null
                ? reservationRepository.findByStatus(statusFilter)
                : reservationRepository.findAll();

        Map<String, User> usersById = userRepository.findAll().stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
        Map<String, Book> booksById = bookRepository.findAll().stream()
                .collect(Collectors.toMap(Book::getId, Function.identity(), (a, b) -> a));

        Set<String> waitingBookIds = all.stream()
                .filter(r -> r.getStatus() == ReservationStatus.WAITING)
                .map(Reservation::getBookId)
                .collect(Collectors.toSet());
        Map<String, Integer> positions = reservationMapper.computeWaitingPositions(waitingBookIds);

        List<ReservationResponse> filtered = all.stream()
                .filter(res -> trimmedBookId == null || trimmedBookId.equals(res.getBookId()))
                .sorted(LIBRARIAN_ORDER)
                .map(res -> reservationMapper.toResponse(
                        res,
                        usersById.get(res.getStudentId()),
                        booksById.get(res.getBookId()),
                        positions.get(res.getId())))
                .filter(dto -> matchesQuery(dto, normalizedQuery))
                .toList();

        return PaginationSupport.slice(filtered, page, size);
    }

    private static int statusPriority(ReservationStatus status) {
        return switch (status) {
            case READY -> 0;
            case WAITING -> 1;
            case FULFILLED -> 2;
            case CANCELLED -> 3;
            case EXPIRED -> 4;
        };
    }

    private static boolean matchesQuery(ReservationResponse dto, String normalizedQuery) {
        if (normalizedQuery == null) {
            return true;
        }
        return containsIgnoreCase(dto.studentName(), normalizedQuery)
                || containsIgnoreCase(dto.studentCode(), normalizedQuery)
                || containsIgnoreCase(dto.bookTitle(), normalizedQuery)
                || containsIgnoreCase(dto.bookAuthor(), normalizedQuery);
    }

    private static boolean containsIgnoreCase(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static ReservationStatus parseOptionalStatus(String statusParam) {
        if (statusParam == null || statusParam.isBlank()) {
            return null;
        }
        try {
            return ReservationStatus.valueOf(statusParam.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ValidationException(
                    "Invalid reservation status filter. Allowed values: WAITING, READY, FULFILLED, CANCELLED, EXPIRED.",
                    Map.of("status", "Invalid reservation status value."));
        }
    }
}
