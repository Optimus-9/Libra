package com.libra.controller;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.libra.dto.NotificationResponse;
import com.libra.model.NotificationType;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import com.libra.security.LibraUserPrincipal;
import com.libra.security.MongoUserDetailsService;
import com.libra.security.SecurityConfig;
import com.libra.service.NotificationService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = NotificationController.class)
@Import({SecurityConfig.class, MongoUserDetailsService.class})
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationService notificationService;

    @MockitoBean
    private UserRepository userRepository;

    private LibraUserPrincipal principal(Role role) {
        Instant now = Instant.parse("2026-12-16T08:00:00Z");
        User u = role == Role.LIBRARIAN
                ? User.createLibrarian("lib-1", "lib@example.test", "Meera", "hash", "Central", now)
                : User.createStudent("stu-1", "stu@example.test", "Ananya", "hash", "CS", "STU-01", List.of(), now);
        return new LibraUserPrincipal(u);
    }

    @Test
    void enforcesStudentOnlyAccessAndReturnsDerivedNotifications() throws Exception {
        mockMvc.perform(get("/api/notifications/me")).andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/notifications/me").with(user(principal(Role.LIBRARIAN))))
                .andExpect(status().isForbidden());

        Instant ts = Instant.parse("2026-12-16T08:00:00Z");
        NotificationResponse alert = new NotificationResponse(
                "overdue:loan-002",
                NotificationType.OVERDUE,
                "Overdue loan: Operating System Concepts",
                "Was due on 2026-12-12 (4 days overdue, accrued fine ₹20).",
                "loan-002",
                "book-012",
                "Operating System Concepts",
                LocalDate.of(2026, 12, 12),
                ts,
                "/app/my-loans");
        when(notificationService.getNotificationsForStudent("stu-1")).thenReturn(List.of(alert));

        mockMvc.perform(get("/api/notifications/me").with(user(principal(Role.STUDENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("overdue:loan-002"))
                .andExpect(jsonPath("$[0].type").value("OVERDUE"));
    }
}
