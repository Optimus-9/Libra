package com.libra.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * Thrown when client inputs violate domain validation rules (HTTP 400).
 */
public class ValidationException extends LibraException {

    public ValidationException(String message) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, Map.of());
    }

    public ValidationException(String message, Map<String, String> fieldErrors) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, fieldErrors);
    }
}
