package com.libra.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.libra.security.LoginRateLimiter.RateLimitDecision;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class LoginRateLimiterTest {

    @Test
    void enforcesNormalizedAccountAndIpLimitsAndExpiresWithoutPermanentLockout() {
        AtomicReference<Instant> current =
                new AtomicReference<>(Instant.parse("2026-12-16T10:00:00Z"));
        Clock clock = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneId.of("UTC");
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return current.get();
            }
        };

        LoginRateLimiter limiter = new LoginRateLimiter(clock, 300L, 3, 5, 16);

        assertTrue(limiter.checkAllowed("198.51.100.10", "Student@Example.Test").allowed());

        limiter.recordFailure("198.51.100.10", "  student@example.test ");
        limiter.recordFailure("198.51.100.10", "STUDENT@EXAMPLE.TEST");
        assertTrue(limiter.checkAllowed("198.51.100.10", "student@example.test").allowed());

        // 3rd failure hits per-account limit (maxAttemptsPerAccount = 3)
        limiter.recordFailure("198.51.100.10", "student@example.test");
        RateLimitDecision blockedAccount =
                limiter.checkAllowed("198.51.100.10", "student@example.test");
        assertFalse(blockedAccount.allowed());
        assertEquals(300L, blockedAccount.retryAfterSeconds());

        // Same IP targeting a different normalized account is still allowed until per-IP limit (5)
        assertTrue(limiter.checkAllowed("198.51.100.10", "other@example.test").allowed());
        limiter.recordFailure("198.51.100.10", "other@example.test");
        limiter.recordFailure("198.51.100.10", "third@example.test");

        // 5th total failure from this IP triggers per-IP throttling for any account
        RateLimitDecision blockedIp = limiter.checkAllowed("198.51.100.10", "fresh@example.test");
        assertFalse(blockedIp.allowed());
        assertTrue(blockedIp.retryAfterSeconds() > 0L);

        // Unrelated IP remains unaffected
        assertTrue(limiter.checkAllowed("198.51.100.99", "fresh@example.test").allowed());

        // Advancing clock past 300s restores access automatically (never permanent lockout)
        current.set(current.get().plusSeconds(301));
        RateLimitDecision restored = limiter.checkAllowed("198.51.100.10", "student@example.test");
        assertTrue(restored.allowed());
        assertEquals(0L, restored.retryAfterSeconds());
    }

    @Test
    void resetsAccountBucketOnSuccessAndBoundsTrackedEntries() {
        AtomicReference<Instant> current =
                new AtomicReference<>(Instant.parse("2026-12-16T10:00:00Z"));
        Clock clock = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneId.of("UTC");
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return current.get();
            }
        };

        LoginRateLimiter limiter = new LoginRateLimiter(clock, 300L, 2, 10, 16);

        limiter.recordFailure("203.0.113.5", "user@example.test");
        limiter.recordSuccess("203.0.113.5", "USER@example.test");

        // Fresh 2-attempt allowance after successful sign-in
        limiter.recordFailure("203.0.113.5", "user@example.test");
        assertTrue(limiter.checkAllowed("203.0.113.5", "user@example.test").allowed());

        // Overflow bounded LRU capacity (16) and verify map never exceeds cap
        for (int i = 0; i < 40; i++) {
            limiter.recordFailure("10.0.0." + i, "user" + i + "@example.test");
        }
        assertEquals(16, limiter.trackedAccountCount());
        assertEquals(16, limiter.trackedIpCount());
    }
}
