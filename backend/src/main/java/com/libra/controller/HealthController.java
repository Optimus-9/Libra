package com.libra.controller;

import com.libra.dto.DatabaseHealthResponse;
import com.libra.dto.HealthResponse;
import com.libra.service.DatabaseHealthProbe;
import java.time.Clock;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public application and database health endpoints.
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final DatabaseHealthProbe databaseHealthProbe;
    private final Clock clock;

    public HealthController(DatabaseHealthProbe databaseHealthProbe, Clock clock) {
        this.databaseHealthProbe = databaseHealthProbe;
        this.clock = clock;
    }

    @GetMapping
    public ResponseEntity<HealthResponse> applicationHealth() {
        return ResponseEntity.ok(new HealthResponse("UP", "libra-backend", Instant.now(clock)));
    }

    @GetMapping("/db")
    public ResponseEntity<DatabaseHealthResponse> databaseHealth() {
        DatabaseHealthProbe.DatabaseHealthResult result = databaseHealthProbe.checkDatabaseHealth();
        Instant now = Instant.now(clock);
        if (result.reachable()) {
            return ResponseEntity.ok(
                    new DatabaseHealthResponse("UP", "reachable", null, result.message(), now));
        }
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new DatabaseHealthResponse(
                        "DOWN", "unreachable", "DATABASE_UNAVAILABLE", result.message(), now));
    }
}
