package com.libra.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.libra.dto.PageResponse;
import com.libra.dto.ReservationResponse;
import com.libra.exception.ForbiddenException;
import com.libra.model.ReservationStatus;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import com.libra.security.LibraUserPrincipal;
import com.libra.security.MongoUserDetailsService;
import com.libra.security.SecurityConfig;
import com.libra.service.CirculationCoordinator;
import com.libra.service.ReservationQueryService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ReservationController.class)
@Import({SecurityConfig.class, MongoUserDetailsService.class})
class ReservationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CirculationCoordinator circulationCoordinator;

    @MockitoBean
    private ReservationQueryService reservationQueryService;

    @MockitoBean
    private UserRepository userRepository;

    private LibraUserPrincipal principal(Role role) {
        Instant now = Instant.parse("2026-12-16T10:00:00Z");
        User u = role == Role.LIBRARIAN
                ? User.createLibrarian("lib-1", "lib@example.test", "Meera", "hash", "Central", now)
                : User.createStudent("stu-1", "stu@example.test", "Ananya", "hash", "CS", "STU-01", List.of(), now);
        return new LibraUserPrincipal(u);
    }

    @Test
    void enforcesRoleCsrfAndOwnershipBoundariesOnReservations() throws Exception {
        mockMvc.perform(get("/api/reservations/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mockMvc.perform(get("/api/reservations").with(user(principal(Role.STUDENT))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(post("/api/reservations")
                        .with(user(principal(Role.LIBRARIAN)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":\"book-015\"}"))
                .andExpect(status().isForbidden());

        // Missing CSRF rejected
        mockMvc.perform(post("/api/reservations")
                        .with(user(principal(Role.STUDENT)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":\"book-015\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));

        Instant now = Instant.parse("2026-12-16T10:00:00Z");
        ReservationResponse waiting = new ReservationResponse(
                "res-1",
                "stu-1",
                "Ananya",
                "STU-01",
                "book-015",
                "SICP",
                "Harold Abelson",
                ReservationStatus.WAITING,
                now,
                null,
                now,
                1);
        when(circulationCoordinator.createReservation("stu-1", "book-015")).thenReturn(waiting);
        when(reservationQueryService.listMyReservations("stu-1")).thenReturn(List.of(waiting));
        when(reservationQueryService.listReservations(null, null, null, 0, 20))
                .thenReturn(new PageResponse<>(List.of(waiting), 0, 20, 1, 1));

        mockMvc.perform(post("/api/reservations")
                        .with(user(principal(Role.STUDENT)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":\"book-015\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("res-1"))
                .andExpect(jsonPath("$.waitingPosition").value(1));

        mockMvc.perform(get("/api/reservations/me").with(user(principal(Role.STUDENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bookId").value("book-015"));

        doThrow(new ForbiddenException("You can only cancel your own reservations."))
                .when(circulationCoordinator).cancelReservation(eq("stu-1"), eq("res-other"));
        mockMvc.perform(delete("/api/reservations/res-other")
                        .with(user(principal(Role.STUDENT)))
                        .with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(delete("/api/reservations/res-1")
                        .with(user(principal(Role.STUDENT)))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/reservations").with(user(principal(Role.LIBRARIAN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1));
    }
}
