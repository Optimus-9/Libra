package com.libra.controller;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.libra.dto.BookResponse;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.recommendation.Recommendation;
import com.libra.repository.UserRepository;
import com.libra.security.LibraUserPrincipal;
import com.libra.security.MongoUserDetailsService;
import com.libra.security.SecurityConfig;
import com.libra.service.RecommendationService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = RecommendationController.class)
@Import({SecurityConfig.class, MongoUserDetailsService.class})
class RecommendationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RecommendationService recommendationService;

    @MockitoBean
    private UserRepository userRepository;

    private LibraUserPrincipal principal(Role role) {
        Instant now = Instant.parse("2026-12-16T06:00:00Z");
        User u = role == Role.LIBRARIAN
                ? User.createLibrarian("lib-1", "lib@example.test", "Meera", "hash", "Central", now)
                : User.createStudent("stu-1", "stu@example.test", "Ananya", "hash", "CS", "STU-01", List.of("Programming"), now);
        return new LibraUserPrincipal(u);
    }

    @Test
    void enforcesStudentRoleAndReturnsExplainableRecommendations() throws Exception {
        mockMvc.perform(get("/api/recommendations"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mockMvc.perform(get("/api/recommendations").with(user(principal(Role.LIBRARIAN))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        BookResponse book = new BookResponse(
                "book-006",
                "Java Concurrency in Practice",
                "Brian Goetz",
                "9780321349606",
                "Programming",
                List.of("java", "concurrency"),
                "Thread safety and concurrent JVM design.",
                null,
                "1",
                "PR-03",
                "A",
                3,
                3,
                false);
        when(recommendationService.recommendForStudent("stu-1"))
                .thenReturn(List.of(new Recommendation(
                        book, 8, List.of("Matches your preferred category: Programming", "Matches your interest in java"))));

        mockMvc.perform(get("/api/recommendations").with(user(principal(Role.STUDENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].book.id").value("book-006"))
                .andExpect(jsonPath("$[0].score").value(8))
                .andExpect(jsonPath("$[0].reasons[0]").value("Matches your preferred category: Programming"));

        when(recommendationService.recommendForStudent("stu-1")).thenReturn(List.of());
        mockMvc.perform(get("/api/recommendations").with(user(principal(Role.STUDENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
