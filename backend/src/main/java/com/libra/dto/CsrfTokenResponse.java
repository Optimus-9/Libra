package com.libra.dto;

/**
 * CSRF token metadata returned by {@code GET /api/auth/csrf}.
 */
public record CsrfTokenResponse(String headerName, String token) {
}
