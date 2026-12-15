package com.libra.security;

import com.libra.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes consistent JSON error payloads from Spring Security handlers without HTML redirects.
 */
public class JsonSecurityResponseWriter {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public void writeError(HttpServletResponse response, HttpStatus status, String code, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ErrorResponse payload = new ErrorResponse(code, message, Map.of());
        response.getWriter().write(jsonMapper.writeValueAsString(payload));
        response.getWriter().flush();
    }
}
