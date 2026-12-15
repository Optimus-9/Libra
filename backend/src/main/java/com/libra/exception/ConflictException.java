package com.libra.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a domain rule or uniqueness invariant prevents a mutation (HTTP 409).
 */
public class ConflictException extends LibraException {

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
