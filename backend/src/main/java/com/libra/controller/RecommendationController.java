package com.libra.controller;

import com.libra.recommendation.Recommendation;
import com.libra.security.LibraUserPrincipal;
import com.libra.service.RecommendationService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes explainable Java book recommendations strictly scoped to the authenticated student.
 */
@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @GetMapping
    public ResponseEntity<List<Recommendation>> getRecommendations(
            @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.ok(recommendationService.recommendForStudent(principal.getId()));
    }
}
