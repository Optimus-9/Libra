package com.libra.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.libra.dto.CirculationSummaryResponse;
import com.libra.dto.LoanResponse;
import com.libra.dto.PageResponse;
import com.libra.dto.StudentDashboardResponse;
import com.libra.model.LoanStatus;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import com.libra.security.LibraUserPrincipal;
import com.libra.security.MongoUserDetailsService;
import com.libra.security.SecurityConfig;
import com.libra.service.CirculationCoordinator;
import com.libra.service.LoanQueryService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {LoanController.class, StudentDashboardController.class})
@Import({SecurityConfig.class, MongoUserDetailsService.class})
class LoanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CirculationCoordinator circulationCoordinator;

    @MockitoBean
    private LoanQueryService loanQueryService;

    @MockitoBean
    private UserRepository userRepository;

    private LibraUserPrincipal principal(Role role) {
        Instant now = Instant.parse("2026-12-16T06:00:00Z");
        User u = role == Role.LIBRARIAN
                ? User.createLibrarian("lib-1", "lib@example.test", "Meera", "hash", "Central", now)
                : User.createStudent("stu-1", "stu@example.test", "Ananya", "hash", "CS", "STU-01", List.of(), now);
        return new LibraUserPrincipal(u);
    }

    @Test
    void enforcesAuthenticationAndRoleBoundariesOnCirculationEndpoints() throws Exception {
        mockMvc.perform(get("/api/loans/me")).andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/loans").with(user(principal(Role.STUDENT))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/loans/issue")
                        .with(user(principal(Role.STUDENT)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentId":"stu-1","bookId":"book-1"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/loans/me").with(user(principal(Role.LIBRARIAN))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/student/dashboard").with(user(principal(Role.LIBRARIAN))))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentCanReadOwnLoansAndDashboardAndLibrarianRequiresCsrfForMutations() throws Exception {
        LoanResponse loan = new LoanResponse(
                "loan-1",
                "stu-1",
                "Ananya",
                "STU-01",
                "book-1",
                "Effective Java",
                "Joshua Bloch",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 24),
                null,
                LoanStatus.ACTIVE,
                0,
                0L,
                false,
                null,
                false,
                false,
                0L);
        when(loanQueryService.listStudentLoans("stu-1", null)).thenReturn(List.of(loan));
        when(loanQueryService.getStudentDashboard("stu-1"))
                .thenReturn(new StudentDashboardResponse(1, 0, 0, 2, 0L, 0L, 3));

        mockMvc.perform(get("/api/loans/me").with(user(principal(Role.STUDENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bookTitle").value("Effective Java"));

        mockMvc.perform(get("/api/student/dashboard").with(user(principal(Role.STUDENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeLoanCount").value(1));

        // Missing CSRF token rejected
        mockMvc.perform(post("/api/loans/issue")
                        .with(user(principal(Role.LIBRARIAN)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentId":"stu-1","bookId":"book-1"}
                                """))
                .andExpect(status().isForbidden());

        when(circulationCoordinator.issueBook(eq("lib-1"), any())).thenReturn(loan);
        mockMvc.perform(post("/api/loans/issue")
                        .with(user(principal(Role.LIBRARIAN)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentId":"stu-1","bookId":"book-1"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("loan-1"));

        when(loanQueryService.listLoans(null, false, false, null, null, null, 0, 20))
                .thenReturn(new PageResponse<>(List.of(loan), 0, 20, 1, 1));
        when(loanQueryService.getCirculationSummary())
                .thenReturn(new CirculationSummaryResponse(1, 0, 0, 2, 0L, 0L, 0L, 44, 156, 155, 1, 12));

        mockMvc.perform(get("/api/loans").with(user(principal(Role.LIBRARIAN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1));

        mockMvc.perform(get("/api/loans/summary").with(user(principal(Role.LIBRARIAN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeLoans").value(1));

        // Renewal requires LIBRARIAN + CSRF
        mockMvc.perform(post("/api/loans/loan-1/renew")
                        .with(user(principal(Role.STUDENT)))
                        .with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/loans/loan-1/renew")
                        .with(user(principal(Role.LIBRARIAN))))
                .andExpect(status().isForbidden());

        LoanResponse renewed = new LoanResponse(
                "loan-1",
                "stu-1",
                "Ananya",
                "STU-01",
                "book-1",
                "Effective Java",
                "Joshua Bloch",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 31),
                null,
                LoanStatus.ACTIVE,
                1,
                0L,
                false,
                null,
                false,
                false,
                0L);
        when(circulationCoordinator.renewLoan("lib-1", "loan-1")).thenReturn(renewed);
        mockMvc.perform(post("/api/loans/loan-1/renew")
                        .with(user(principal(Role.LIBRARIAN)))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.renewalCount").value(1))
                .andExpect(jsonPath("$.dueDate").value("2026-12-31"));
    }
}
