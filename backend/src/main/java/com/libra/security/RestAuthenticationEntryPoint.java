package com.libra.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

/**
 * Returns HTTP 401 JSON when an unauthenticated caller requests a protected endpoint.
 */
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final JsonSecurityResponseWriter responseWriter;

    public RestAuthenticationEntryPoint(JsonSecurityResponseWriter responseWriter) {
        this.responseWriter = responseWriter;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException)
            throws IOException {
        responseWriter.writeError(
                response,
                HttpStatus.UNAUTHORIZED,
                "UNAUTHENTICATED",
                "Authentication is required to access this resource.");
    }
}
