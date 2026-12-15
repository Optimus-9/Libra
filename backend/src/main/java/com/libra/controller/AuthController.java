package com.libra.controller;

import com.libra.dto.CsrfTokenResponse;
import com.libra.dto.UserSummary;
import com.libra.exception.ResourceNotFoundException;
import com.libra.model.User;
import com.libra.repository.UserRepository;
import com.libra.security.LibraUserPrincipal;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exposes CSRF token retrieval and current authenticated user profile endpoints.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;

    public AuthController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/csrf")
    public ResponseEntity<CsrfTokenResponse> csrf(CsrfToken csrfToken) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new CsrfTokenResponse(csrfToken.getHeaderName(), csrfToken.getToken()));
    }

    @GetMapping("/me")
    public ResponseEntity<UserSummary> currentUser(
            @AuthenticationPrincipal LibraUserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
        }
        User user = userRepository
                .findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated account not found."));
        return ResponseEntity.ok(UserSummary.from(user));
    }
}
