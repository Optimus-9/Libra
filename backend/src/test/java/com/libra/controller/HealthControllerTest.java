package com.libra.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.libra.config.ClockConfig;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import com.libra.security.LibraUserPrincipal;
import com.libra.security.SecurityConfig;
import com.libra.service.DatabaseHealthProbe;
import com.libra.service.DatabaseHealthProbe.DatabaseHealthResult;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {HealthController.class, AuthController.class})
@Import({SecurityConfig.class, ClockConfig.class})
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DatabaseHealthProbe databaseHealthProbe;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void publicHealthReturnsUp() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("libra-backend"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void databaseHealthReturnsOkWhenReachable() throws Exception {
        when(databaseHealthProbe.checkDatabaseHealth())
                .thenReturn(DatabaseHealthResult.up("MongoDB deployment is reachable."));

        mockMvc.perform(get("/api/health/db"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("reachable"))
                .andExpect(jsonPath("$.code").doesNotExist());
    }

    @Test
    void databaseHealthReturnsServiceUnavailableWithoutSecretsWhenDown() throws Exception {
        when(databaseHealthProbe.checkDatabaseHealth())
                .thenReturn(DatabaseHealthResult.down("MongoDB deployment is currently unreachable."));

        mockMvc.perform(get("/api/health/db"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(jsonPath("$.database").value("unreachable"))
                .andExpect(jsonPath("$.code").value("DATABASE_UNAVAILABLE"))
                .andExpect(content().string(not(containsString("mongodb"))))
                .andExpect(content().string(not(containsString("password"))));
    }

    @Test
    void csrfEndpointReturnsTokenWithNoStoreCacheControl() throws Exception {
        mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void unauthenticatedProtectedEndpointReturnsJson401() throws Exception {
        mockMvc.perform(get("/api/protected-check"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void postWithoutCsrfTokenIsRejectedWith403Json() throws Exception {
        mockMvc.perform(post("/api/protected-check"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
    }

    @Test
    void authenticatedMissingApiRouteReturnsJson404NotHtml() throws Exception {
        User student = User.createStudent(
                "stu-1",
                "stu@example.test",
                "Ananya",
                "hash",
                "CS",
                "STU-01",
                List.of(),
                Instant.parse("2026-12-16T10:00:00Z"));
        mockMvc.perform(get("/api/nonexistent-endpoint").with(user(new LibraUserPrincipal(student))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
