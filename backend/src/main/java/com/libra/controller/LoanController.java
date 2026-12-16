package com.libra.controller;

import com.libra.dto.CirculationSummaryResponse;
import com.libra.dto.IssueLoanRequest;
import com.libra.dto.LoanResponse;
import com.libra.dto.PageResponse;
import com.libra.security.LibraUserPrincipal;
import com.libra.service.CirculationCoordinator;
import com.libra.service.LoanQueryService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Thin REST controller exposing librarian circulation mutations/queries and student loan views.
 */
@RestController
@RequestMapping("/api/loans")
public class LoanController {

    private final CirculationCoordinator circulationCoordinator;
    private final LoanQueryService loanQueryService;

    public LoanController(
            CirculationCoordinator circulationCoordinator, LoanQueryService loanQueryService) {
        this.circulationCoordinator = circulationCoordinator;
        this.loanQueryService = loanQueryService;
    }

    @PostMapping("/issue")
    public ResponseEntity<LoanResponse> issueLoan(
            @Valid @RequestBody IssueLoanRequest request,
            @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(circulationCoordinator.issueBook(principal.getId(), request));
    }

    @PostMapping("/{id}/return")
    public ResponseEntity<LoanResponse> returnLoan(
            @PathVariable String id, @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.ok(circulationCoordinator.returnBook(principal.getId(), id));
    }

    @PostMapping("/{id}/renew")
    public ResponseEntity<LoanResponse> renewLoan(
            @PathVariable String id, @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.ok(circulationCoordinator.renewLoan(principal.getId(), id));
    }

    @PostMapping("/{id}/settle-fine")
    public ResponseEntity<LoanResponse> settleFine(
            @PathVariable String id, @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.ok(circulationCoordinator.settleFine(principal.getId(), id));
    }

    @GetMapping
    public ResponseEntity<PageResponse<LoanResponse>> listLoans(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "false") boolean overdueOnly,
            @RequestParam(defaultValue = "false") boolean unsettledFineOnly,
            @RequestParam(required = false) String studentId,
            @RequestParam(required = false) String bookId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(
                loanQueryService.listLoans(
                        status, overdueOnly, unsettledFineOnly, studentId, bookId, q, page, size));
    }

    @GetMapping("/summary")
    public ResponseEntity<CirculationSummaryResponse> summary() {
        return ResponseEntity.ok(loanQueryService.getCirculationSummary());
    }

    @GetMapping("/me")
    public ResponseEntity<List<LoanResponse>> myLoans(
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.ok(loanQueryService.listStudentLoans(principal.getId(), status));
    }
}
