package com.libra.dto;

import java.time.Instant;

/**
 * Public application liveness payload returned by {@code GET /api/health}.
 */
public record HealthResponse(String status, String service, Instant timestamp) {
}
