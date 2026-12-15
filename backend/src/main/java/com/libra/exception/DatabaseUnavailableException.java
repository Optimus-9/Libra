package com.libra.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when MongoDB Atlas is temporarily unavailable (HTTP 503).
 */
public class DatabaseUnavailableException extends LibraException {

    public DatabaseUnavailableException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "DATABASE_UNAVAILABLE", message);
    }
}
