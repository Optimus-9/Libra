package com.libra.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;

/**
 * Returns HTTP 403 JSON for authorization and CSRF validation failures.
 */
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final JsonSecurityResponseWriter responseWriter;

    public RestAccessDeniedHandler(JsonSecurityResponseWriter responseWriter) {
        this.responseWriter = responseWriter;
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException)
            throws IOException {
        boolean csrfFailure = accessDeniedException instanceof CsrfException;
        String code = csrfFailure ? "CSRF_INVALID" : "FORBIDDEN";
        String message = csrfFailure
                ? "Invalid or missing CSRF token."
                : "You do not have permission to perform this action.";
        responseWriter.writeError(response, HttpStatus.FORBIDDEN, code, message);
    }
}
