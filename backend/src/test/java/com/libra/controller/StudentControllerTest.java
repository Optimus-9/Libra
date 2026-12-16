package com.libra.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.libra.dto.PageResponse;
import com.libra.dto.UserSummary;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import com.libra.security.LibraUserPrincipal;
import com.libra.security.MongoUserDetailsService;
import com.libra.security.SecurityConfig;
import com.libra.service.MemberService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = StudentController.class)
@Import({SecurityConfig.class, MongoUserDetailsService.class})
class StudentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MemberService memberService;

    @MockitoBean
    private UserRepository userRepository;

    private LibraUserPrincipal principal(Role role) {
        Instant now = Instant.parse("2026-12-15T10:00:00Z");
        User u = role == Role.LIBRARIAN
                ? User.createLibrarian("lib-1", "lib@example.test", "Lib", "hash", "Central", now)
                : User.createStudent("stu-1", "stu@example.test", "Stu", "hash", "CS", "S-1", List.of(), now);
        return new LibraUserPrincipal(u);
    }

    @Test
    void studentCannotAccessStudentManagementEndpoints() throws Exception {
        mockMvc.perform(get("/api/students").with(user(principal(Role.STUDENT))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(patch("/api/students/me/preferences")
                        .with(user(principal(Role.LIBRARIAN)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"readingGoal\":15}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(patch("/api/students/me/preferences")
                        .with(user(principal(Role.STUDENT)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"readingGoal\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        UserSummary updated = new UserSummary(
                "stu-1",
                "Stu",
                "stu@example.test",
                Role.STUDENT,
                true,
                "CS",
                "S-1",
                List.of("Programming", "Science"),
                18);
        when(memberService.updateSelfPreferences(eq("stu-1"), any())).thenReturn(updated);

        mockMvc.perform(patch("/api/students/me/preferences")
                        .with(user(principal(Role.STUDENT)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"preferredCategories\":[\"Programming\",\"Science\"],\"readingGoal\":18}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.readingGoal").value(18))
                .andExpect(jsonPath("$.preferredCategories[1]").value("Science"));
    }

    @Test
    void librarianCanListCreateAndUpdateStudents() throws Exception {
        UserSummary sample = new UserSummary(
                "user-stu-1",
                "Rohan Das",
                "rohan@example.test",
                Role.STUDENT,
                true,
                "Computer Science",
                "STU-01",
                List.of("Programming"),
                12);

        when(memberService.listStudents(null, 0, 20))
                .thenReturn(new PageResponse<>(List.of(sample), 0, 20, 1, 1));
        when(memberService.createStudent(any())).thenReturn(sample);
        when(memberService.updateStudentProfile(eq("user-stu-1"), any())).thenReturn(sample);

        mockMvc.perform(get("/api/students").with(user(principal(Role.LIBRARIAN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].studentCode").value("STU-01"));

        mockMvc.perform(post("/api/students")
                        .with(user(principal(Role.LIBRARIAN)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Rohan Das",
                                  "email": "rohan@example.test",
                                  "password": "StudentPass#2026",
                                  "department": "Computer Science",
                                  "studentCode": "STU-01",
                                  "preferredCategories": ["Programming"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("rohan@example.test"));

        mockMvc.perform(put("/api/students/user-stu-1")
                        .with(user(principal(Role.LIBRARIAN)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Rohan Das",
                                  "department": "Computer Science",
                                  "preferredCategories": ["Programming"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("user-stu-1"));
    }
}
