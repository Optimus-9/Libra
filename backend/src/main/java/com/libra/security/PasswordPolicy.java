package com.libra.security;

import com.libra.exception.ValidationException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Enforces BCrypt-compatible password bounds across member provisioning and demo seeding.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_UTF8_BYTES = 72;

    private PasswordPolicy() {
    }

    public static void validate(String rawPassword, String fieldName) {
        if (rawPassword == null || rawPassword.length() < MIN_LENGTH) {
            throw new ValidationException(
                    "Password must be at least " + MIN_LENGTH + " characters long.",
                    Map.of(fieldName, "Password must be at least " + MIN_LENGTH + " characters long."));
        }
        int byteLength = rawPassword.getBytes(StandardCharsets.UTF_8).length;
        if (byteLength > MAX_UTF8_BYTES) {
            throw new ValidationException(
                    "Password must not exceed " + MAX_UTF8_BYTES + " UTF-8 bytes.",
                    Map.of(fieldName, "Password must not exceed " + MAX_UTF8_BYTES + " UTF-8 bytes."));
        }
    }
}
