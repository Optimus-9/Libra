package com.libra.controller;

import com.libra.dto.AdjustStockRequest;
import com.libra.dto.BookResponse;
import com.libra.dto.BookSearchResult;
import com.libra.dto.CatalogueSummaryResponse;
import com.libra.dto.CreateBookRequest;
import com.libra.dto.PageResponse;
import com.libra.dto.UpdateBookRequest;
import com.libra.security.LibraUserPrincipal;
import com.libra.service.BookService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for catalogue browsing and librarian inventory management.
 */
@RestController
@RequestMapping("/api/books")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<BookSearchResult>> listBooks(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "false") boolean availableOnly,
            @RequestParam(defaultValue = "false") boolean includeArchived,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "title") String sort,
            @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.ok(
                bookService.listBooks(
                        q,
                        category,
                        availableOnly,
                        includeArchived,
                        page,
                        size,
                        sort,
                        principal.getRole()));
    }

    @GetMapping("/categories")
    public ResponseEntity<List<String>> listCategories() {
        return ResponseEntity.ok(bookService.listCategories());
    }

    @GetMapping("/summary")
    public ResponseEntity<CatalogueSummaryResponse> catalogueSummary(
            @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.ok(bookService.getCatalogueSummary(principal.getRole()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BookResponse> getBook(
            @PathVariable String id,
            @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.ok(bookService.getBookById(id, principal.getRole()));
    }

    @PostMapping
    public ResponseEntity<BookResponse> createBook(@Valid @RequestBody CreateBookRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookService.createBook(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<BookResponse> updateBook(
            @PathVariable String id,
            @Valid @RequestBody UpdateBookRequest request) {
        return ResponseEntity.ok(bookService.updateBookMetadata(id, request));
    }

    @PatchMapping("/{id}/stock")
    public ResponseEntity<BookResponse> adjustStock(
            @PathVariable String id,
            @Valid @RequestBody AdjustStockRequest request) {
        return ResponseEntity.ok(bookService.adjustStock(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> archiveBook(@PathVariable String id) {
        bookService.archiveBook(id);
        return ResponseEntity.noContent().build();
    }
}
