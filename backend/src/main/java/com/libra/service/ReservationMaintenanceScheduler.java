package com.libra.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Periodic reservation maintenance delegating to {@link CirculationCoordinator} so cleanup uses the
 * exact same locked transaction path as interactive operations.
 */
@Component
public class ReservationMaintenanceScheduler {

    private static final String UNCONFIGURED_MARKER = "unconfigured.invalid";

    private final CirculationCoordinator circulationCoordinator;
    private final String mongoUri;

    public ReservationMaintenanceScheduler(
            CirculationCoordinator circulationCoordinator,
            @Value("${spring.mongodb.uri:}") String mongoUri) {
        this.circulationCoordinator = circulationCoordinator;
        this.mongoUri = mongoUri;
    }

    @Scheduled(fixedDelay = 300_000L, initialDelay = 60_000L)
    public void cleanupExpiredReservations() {
        if (!StringUtils.hasText(mongoUri) || mongoUri.contains(UNCONFIGURED_MARKER)) {
            return;
        }
        circulationCoordinator.reconcileExpiredReservationsIfAny();
    }
}
