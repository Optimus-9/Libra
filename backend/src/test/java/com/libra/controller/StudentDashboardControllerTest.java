package com.libra.controller;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.libra.dto.StudentDashboardResponse;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import com.libra.security.LibraUserPrincipal;
import com.libra.security.MongoUserDetailsService;
import com.libra.security.SecurityConfig;
import com.libra.service.LoanQueryService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = StudentDashboardController.class)
@Import({SecurityConfig.class, MongoUserDetailsService.class})
class StudentDashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LoanQueryService loanQueryService;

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
    void enforcesStudentOnlyAccessOnStudentDashboard() throws Exception {
        mockMvc.perform(get("/api/student/dashboard"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mockMvc.perform(get("/api/student/dashboard").with(user(principal(Role.LIBRARIAN))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        when(loanQueryService.getStudentDashboard("stu-1"))
                .thenReturn(new StudentDashboardResponse(2L, 1L, 1L, 5L, 1500L, 500L, 3));

        mockMvc.perform(get("/api/student/dashboard").with(user(principal(Role.STUDENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeLoanCount").value(2))
                .andExpect(jsonPath("$.overdueCount").value(1))
                .andExpect(jsonPath("$.dueSoonCount").value(1))
                .andExpect(jsonPath("$.completedLoanCount").value(5))
                .andExpect(jsonPath("$.currentFinePaise").value(1500))
                .andExpect(jsonPath("$.unsettledFinePaise").value(500))
                .andExpect(jsonPath("$.maxActiveLoans").value(3));
    }
}
