package com.libra.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.libra.dto.BookResponse;
import com.libra.dto.BookSearchResult;
import com.libra.dto.CatalogueSummaryResponse;
import com.libra.dto.PageResponse;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import com.libra.security.LibraUserPrincipal;
import com.libra.security.MongoUserDetailsService;
import com.libra.security.SecurityConfig;
import com.libra.service.BookService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = BookController.class)
@Import({SecurityConfig.class, MongoUserDetailsService.class})
class BookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookService bookService;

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
    void studentCanListAndViewBooksButCannotMutateInventory() throws Exception {
        BookResponse sample = new BookResponse(
                "book-001",
                "Systems Design",
                "Maya Rao",
                null,
                "Computer Science",
                List.of("systems"),
                "Foundations of scalable architecture.",
                null,
                "1",
                "CS-01",
                "A",
                3,
                3,
                false);
        when(bookService.listBooks(null, null, false, false, 0, 20, "title", Role.STUDENT))
                .thenReturn(new PageResponse<>(List.of(new BookSearchResult(sample, null)), 0, 20, 1, 1));
        when(bookService.getBookById("book-001", Role.STUDENT)).thenReturn(sample);

        mockMvc.perform(get("/api/books").with(user(principal(Role.STUDENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].book.title").value("Systems Design"));

        when(bookService.listBooks("Systms", null, false, false, 0, 20, "relevance", Role.STUDENT))
                .thenReturn(new PageResponse<>(List.of(new BookSearchResult(sample, "FUZZY")), 0, 20, 1, 1));
        mockMvc.perform(get("/api/books")
                        .param("q", "Systms")
                        .param("sort", "relevance")
                        .with(user(principal(Role.STUDENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].matchType").value("FUZZY"));

        mockMvc.perform(get("/api/books/book-001").with(user(principal(Role.STUDENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.floor").value("1"))
                .andExpect(jsonPath("$.rack").value("CS-01"));

        mockMvc.perform(post("/api/books")
                        .with(user(principal(Role.STUDENT)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void librarianCanCreateAdjustStockAndArchiveBooks() throws Exception {
        BookResponse created = new BookResponse(
                "book-100",
                "Compiler Design",
                "Arjun Sen",
                null,
                "Computer Science",
                List.of("compilers"),
                "Lexing, parsing, and code generation.",
                null,
                "2",
                "CS-05",
                "C",
                4,
                4,
                false);

        when(bookService.createBook(any())).thenReturn(created);
        when(bookService.adjustStock(eq("book-100"), any())).thenReturn(
                new BookResponse(
                        "book-100",
                        "Compiler Design",
                        "Arjun Sen",
                        null,
                        "Computer Science",
                        List.of("compilers"),
                        "Lexing, parsing, and code generation.",
                        null,
                        "2",
                        "CS-05",
                        "C",
                        6,
                        6,
                        false));

        mockMvc.perform(post("/api/books")
                        .with(user(principal(Role.LIBRARIAN)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Compiler Design",
                                  "author": "Arjun Sen",
                                  "category": "Computer Science",
                                  "tags": ["compilers"],
                                  "description": "Lexing, parsing, and code generation.",
                                  "floor": "2",
                                  "rack": "CS-05",
                                  "shelf": "C",
                                  "totalCopies": 4
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("book-100"));

        mockMvc.perform(patch("/api/books/book-100/stock")
                        .with(user(principal(Role.LIBRARIAN)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"totalCopies\": 6}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCopies").value(6));

        mockMvc.perform(delete("/api/books/book-100")
                        .with(user(principal(Role.LIBRARIAN)))
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    void catalogueSummaryAllowsStudentsAndLibrariansAndRejectsUnauthenticated() throws Exception {
        when(bookService.getCatalogueSummary(Role.STUDENT))
                .thenReturn(new CatalogueSummaryResponse(44L, null, 150L, 120L, 25L, 5L));
        when(bookService.getCatalogueSummary(Role.LIBRARIAN))
                .thenReturn(new CatalogueSummaryResponse(44L, 2L, 150L, 120L, 25L, 5L));

        mockMvc.perform(get("/api/books/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mockMvc.perform(get("/api/books/summary").with(user(principal(Role.STUDENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeTitles").value(44))
                .andExpect(jsonPath("$.archivedTitles").doesNotExist())
                .andExpect(jsonPath("$.availableCopies").value(120))
                .andExpect(jsonPath("$.onLoanCopies").value(25))
                .andExpect(jsonPath("$.heldForCollectionCopies").value(5));

        mockMvc.perform(get("/api/books/summary").with(user(principal(Role.LIBRARIAN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeTitles").value(44))
                .andExpect(jsonPath("$.archivedTitles").value(2));
    }
}
