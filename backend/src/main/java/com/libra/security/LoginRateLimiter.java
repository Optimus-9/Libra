package com.libra.security;

import com.libra.model.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Bounded, time-expiring in-memory login throttling tracker keyed independently by client IP
 * address and normalized email account. Prevents brute-force password guessing while avoiding
 * permanent lockouts or unbounded heap growth.
 */
public class LoginRateLimiter {

    public static final int MIN_TRACKED_ENTRIES = 16;

    private final Clock clock;
    private final Duration window;
    private final int maxAttemptsPerAccount;
    private final int maxAttemptsPerIp;
    private final int maxTrackedEntries;
    private final Map<String, AttemptWindow> accountWindows;
    private final Map<String, AttemptWindow> ipWindows;

    public LoginRateLimiter(
            Clock clock,
            long windowSeconds,
            int maxAttemptsPerAccount,
            int maxAttemptsPerIp,
            int maxTrackedEntries) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        if (windowSeconds <= 0) {
            throw new IllegalArgumentException("windowSeconds must be positive.");
        }
        if (maxAttemptsPerAccount <= 0 || maxAttemptsPerIp <= 0) {
            throw new IllegalArgumentException("maxAttempts thresholds must be positive.");
        }
        if (maxTrackedEntries < MIN_TRACKED_ENTRIES) {
            throw new IllegalArgumentException(
                    "maxTrackedEntries must be at least " + MIN_TRACKED_ENTRIES + ".");
        }
        this.window = Duration.ofSeconds(windowSeconds);
        this.maxAttemptsPerAccount = maxAttemptsPerAccount;
        this.maxAttemptsPerIp = maxAttemptsPerIp;
        this.maxTrackedEntries = maxTrackedEntries;
        this.accountWindows = createBoundedMap(maxTrackedEntries);
        this.ipWindows = createBoundedMap(maxTrackedEntries);
    }

    public RateLimitDecision checkAllowed(String clientIp, String rawEmail) {
        Instant now = Instant.now(clock);
        String ipKey = normalizeIp(clientIp);
        String accountKey = normalizeAccount(rawEmail);

        synchronized (this) {
            long accountRetry = remainingLockSeconds(accountWindows, accountKey, maxAttemptsPerAccount, now);
            long ipRetry = remainingLockSeconds(ipWindows, ipKey, maxAttemptsPerIp, now);
            long maxRetry = Math.max(accountRetry, ipRetry);
            if (maxRetry > 0L) {
                return new RateLimitDecision(false, maxRetry);
            }
            return new RateLimitDecision(true, 0L);
        }
    }

    public void recordFailure(String clientIp, String rawEmail) {
        Instant now = Instant.now(clock);
        String ipKey = normalizeIp(clientIp);
        String accountKey = normalizeAccount(rawEmail);

        synchronized (this) {
            incrementCounter(ipWindows, ipKey, now);
            if (accountKey != null) {
                incrementCounter(accountWindows, accountKey, now);
            }
        }
    }

    public void recordSuccess(String clientIp, String rawEmail) {
        String accountKey = normalizeAccount(rawEmail);
        if (accountKey == null) {
            return;
        }
        synchronized (this) {
            // Reset only the authenticated account bucket so unrelated IP abuse remains bounded.
            accountWindows.remove(accountKey);
        }
    }

    synchronized int trackedAccountCount() {
        purgeExpired(accountWindows, Instant.now(clock));
        return accountWindows.size();
    }

    synchronized int trackedIpCount() {
        purgeExpired(ipWindows, Instant.now(clock));
        return ipWindows.size();
    }

    private long remainingLockSeconds(
            Map<String, AttemptWindow> store, String key, int maxAttempts, Instant now) {
        if (key == null) {
            return 0L;
        }
        AttemptWindow entry = store.get(key);
        if (entry == null) {
            return 0L;
        }
        Instant expiresAt = entry.windowStart.plus(window);
        if (!now.isBefore(expiresAt)) {
            store.remove(key);
            return 0L;
        }
        if (entry.failures < maxAttempts) {
            return 0L;
        }
        long remainingSeconds = Duration.between(now, expiresAt).toSeconds();
        return Math.max(1L, remainingSeconds);
    }

    private void incrementCounter(Map<String, AttemptWindow> store, String key, Instant now) {
        purgeExpired(store, now);
        AttemptWindow current = store.get(key);
        if (current == null || !now.isBefore(current.windowStart.plus(window))) {
            store.put(key, new AttemptWindow(now, 1));
            return;
        }
        store.put(key, new AttemptWindow(current.windowStart, current.failures + 1));
    }

    private void purgeExpired(Map<String, AttemptWindow> store, Instant now) {
        Iterator<Map.Entry<String, AttemptWindow>> it = store.entrySet().iterator();
        while (it.hasNext()) {
            AttemptWindow value = it.next().getValue();
            if (!now.isBefore(value.windowStart.plus(window))) {
                it.remove();
            }
        }
    }

    private static Map<String, AttemptWindow> createBoundedMap(int maxEntries) {
        return new LinkedHashMap<>(Math.min(maxEntries, 256), 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, AttemptWindow> eldest) {
                return size() > maxEntries;
            }
        };
    }

    private static String normalizeIp(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            return "unknown";
        }
        return clientIp.trim();
    }

    private static String normalizeAccount(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            return null;
        }
        return User.normalizeEmail(rawEmail);
    }

    public record RateLimitDecision(boolean allowed, long retryAfterSeconds) {
    }

    private record AttemptWindow(Instant windowStart, int failures) {
    }
}
