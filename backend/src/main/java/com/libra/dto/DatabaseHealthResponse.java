package com.libra.dto;

import java.time.Instant;

/**
 * Credential-safe database connectivity status returned by {@code GET /api/health/db}.
 */
public record DatabaseHealthResponse(
        String status,
        String database,
        String code,
        String message,
        Instant timestamp) {
}
