package com.libra.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested book, member, or domain record does not exist or is not visible.
 */
public class ResourceNotFoundException extends LibraException {

    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }
}
