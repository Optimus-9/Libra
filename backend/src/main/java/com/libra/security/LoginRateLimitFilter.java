package com.libra.security;

import com.libra.security.LoginRateLimiter.RateLimitDecision;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Throttles excessive login submissions inside the Spring Security filter chain (after CSRF
 * verification, before {@code UserDetailsService} and {@code BCryptPasswordEncoder}).
 */
public class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final String LOGIN_PATH = "/api/auth/login";

    private final LoginRateLimiter rateLimiter;
    private final JsonSecurityResponseWriter responseWriter;

    public LoginRateLimitFilter(
            LoginRateLimiter rateLimiter, JsonSecurityResponseWriter responseWriter) {
        this.rateLimiter = rateLimiter;
        this.responseWriter = responseWriter;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {
        if (!isLoginPost(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = request.getRemoteAddr();
        String submittedEmail = request.getParameter("email");
        RateLimitDecision decision = rateLimiter.checkAllowed(clientIp, submittedEmail);
        if (!decision.allowed()) {
            response.setHeader("Retry-After", Long.toString(decision.retryAfterSeconds()));
            responseWriter.writeError(
                    response,
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMITED",
                    "Too many failed sign-in attempts. Please wait a few minutes and try again.");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private static boolean isLoginPost(HttpServletRequest request) {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return false;
        }
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        return LOGIN_PATH.equals(path);
    }
}
