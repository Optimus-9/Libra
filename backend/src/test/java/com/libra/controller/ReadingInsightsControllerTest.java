package com.libra.controller;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.libra.dto.CategoryDemandPoint;
import com.libra.dto.ReadingInsightsResponse;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import com.libra.security.LibraUserPrincipal;
import com.libra.security.MongoUserDetailsService;
import com.libra.security.SecurityConfig;
import com.libra.service.ReadingInsightsService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ReadingInsightsController.class)
@Import({SecurityConfig.class, MongoUserDetailsService.class})
class ReadingInsightsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReadingInsightsService readingInsightsService;

    @MockitoBean
    private UserRepository userRepository;

    private LibraUserPrincipal principal(Role role) {
        Instant now = Instant.parse("2026-12-16T08:00:00Z");
        User u = role == Role.LIBRARIAN
                ? User.createLibrarian("lib-1", "lib@example.test", "Meera", "hash", "Central", now)
                : User.createStudent("stu-1", "stu@example.test", "Ananya", "hash", "CS", "STU-01", List.of("Programming"), now);
        return new LibraUserPrincipal(u);
    }

    @Test
    void enforcesStudentOnlyAccessAndReturnsReadingInsights() throws Exception {
        mockMvc.perform(get("/api/reading-insights/me")).andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/reading-insights/me").with(user(principal(Role.LIBRARIAN))))
                .andExpect(status().isForbidden());

        ReadingInsightsResponse response = new ReadingInsightsResponse(
                2026,
                4L,
                4L,
                2L,
                12,
                33,
                List.of("Programming"),
                List.of(new CategoryDemandPoint("Programming", 4L)));
        when(readingInsightsService.getInsightsForStudent("stu-1")).thenReturn(response);

        mockMvc.perform(get("/api/reading-insights/me").with(user(principal(Role.STUDENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedThisYear").value(4))
                .andExpect(jsonPath("$.readingGoal").value(12))
                .andExpect(jsonPath("$.categoryCounts[0].category").value("Programming"));
    }
}
