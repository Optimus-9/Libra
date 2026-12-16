package com.libra.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an authenticated user attempts an action outside their role or resource ownership (HTTP 403).
 */
public class ForbiddenException extends LibraException {

    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }
}
