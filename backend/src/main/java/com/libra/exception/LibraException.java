package com.libra.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * Base typed domain exception mapped to safe JSON API errors by {@link GlobalExceptionHandler}.
 */
public abstract class LibraException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Map<String, String> fieldErrors;

    protected LibraException(HttpStatus status, String code, String message) {
        this(status, code, message, Map.of());
    }

    protected LibraException(
            HttpStatus status, String code, String message, Map<String, String> fieldErrors) {
        super(message);
        this.status = status;
        this.code = code;
        this.fieldErrors = fieldErrors == null ? Map.of() : Map.copyOf(fieldErrors);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
