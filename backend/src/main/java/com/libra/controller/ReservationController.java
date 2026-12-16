package com.libra.controller;

import com.libra.dto.CreateReservationRequest;
import com.libra.dto.PageResponse;
import com.libra.dto.ReservationResponse;
import com.libra.security.LibraUserPrincipal;
import com.libra.service.CirculationCoordinator;
import com.libra.service.ReservationQueryService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for student FIFO reservation requests and librarian queue management.
 */
@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final CirculationCoordinator circulationCoordinator;
    private final ReservationQueryService reservationQueryService;

    public ReservationController(
            CirculationCoordinator circulationCoordinator,
            ReservationQueryService reservationQueryService) {
        this.circulationCoordinator = circulationCoordinator;
        this.reservationQueryService = reservationQueryService;
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> createReservation(
            @Valid @RequestBody CreateReservationRequest request,
            @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(circulationCoordinator.createReservation(principal.getId(), request.bookId()));
    }

    @GetMapping("/me")
    public ResponseEntity<List<ReservationResponse>> myReservations(
            @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.ok(reservationQueryService.listMyReservations(principal.getId()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelReservation(
            @PathVariable String id, @AuthenticationPrincipal LibraUserPrincipal principal) {
        circulationCoordinator.cancelReservation(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<PageResponse<ReservationResponse>> listReservations(
            @RequestParam(required = false) String bookId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(
                reservationQueryService.listReservations(bookId, status, q, page, size));
    }
}
