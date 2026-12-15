package com.libra.controller;

import com.libra.dto.StudentDashboardResponse;
import com.libra.security.LibraUserPrincipal;
import com.libra.service.LoanQueryService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes authenticated student circulation dashboard metrics computed by Java services.
 */
@RestController
@RequestMapping("/api/student")
public class StudentDashboardController {

    private final LoanQueryService loanQueryService;

    public StudentDashboardController(LoanQueryService loanQueryService) {
        this.loanQueryService = loanQueryService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<StudentDashboardResponse> dashboard(
            @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.ok(loanQueryService.getStudentDashboard(principal.getId()));
    }
}
