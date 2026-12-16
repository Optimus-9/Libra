package com.libra.controller;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.libra.dto.AnalyticsResponse;
import com.libra.dto.CategoryDemandPoint;
import com.libra.dto.DailyBorrowingPoint;
import com.libra.dto.TopBookStat;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import com.libra.security.LibraUserPrincipal;
import com.libra.security.MongoUserDetailsService;
import com.libra.security.SecurityConfig;
import com.libra.service.AnalyticsService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AnalyticsController.class)
@Import({SecurityConfig.class, MongoUserDetailsService.class})
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AnalyticsService analyticsService;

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
    void enforcesLibrarianRoleAndReturnsAnalyticsPayload() throws Exception {
        mockMvc.perform(get("/api/analytics"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mockMvc.perform(get("/api/analytics").with(user(principal(Role.STUDENT))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        AnalyticsResponse payload = new AnalyticsResponse(
                44L,
                156L,
                137L,
                19L,
                19L,
                3L,
                12L,
                4L,
                42L,
                3500L,
                1500L,
                2000L,
                List.of(new DailyBorrowingPoint(LocalDate.of(2026, 12, 16), 2L)),
                List.of(new CategoryDemandPoint("Programming", 18L)),
                List.of(new TopBookStat("book-001", "Effective Java", "Joshua Bloch", "Programming", false, 6L)));

        when(analyticsService.getAnalytics()).thenReturn(payload);

        mockMvc.perform(get("/api/analytics").with(user(principal(Role.LIBRARIAN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeTitles").value(44))
                .andExpect(jsonPath("$.assessedFinePaise").value(3500))
                .andExpect(jsonPath("$.dailyBorrowing[0].count").value(2))
                .andExpect(jsonPath("$.categoryDemand[0].category").value("Programming"))
                .andExpect(jsonPath("$.topBooks[0].title").value("Effective Java"));
    }
}
