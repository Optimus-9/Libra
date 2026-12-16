package com.libra.controller;

import com.libra.dto.ReadingInsightsResponse;
import com.libra.security.LibraUserPrincipal;
import com.libra.service.ReadingInsightsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes student-only personal completed-loan progress and category borrowing breakdown.
 */
@RestController
@RequestMapping("/api/reading-insights")
public class ReadingInsightsController {

    private final ReadingInsightsService readingInsightsService;

    public ReadingInsightsController(ReadingInsightsService readingInsightsService) {
        this.readingInsightsService = readingInsightsService;
    }

    @GetMapping("/me")
    public ResponseEntity<ReadingInsightsResponse> myInsights(
            @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.ok(readingInsightsService.getInsightsForStudent(principal.getId()));
    }
}
