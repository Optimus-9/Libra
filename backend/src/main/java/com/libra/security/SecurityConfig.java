package com.libra.security;

import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security configuration enforcing session cookies, BCrypt hashing,
 * session-backed CSRF tokens, bounded login rate limiting, and role-based endpoint authorization.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public LoginRateLimiter loginRateLimiter(
            ObjectProvider<Clock> clockProvider,
            @Value("${libra.security.login-rate-limit.window-seconds:300}") long windowSeconds,
            @Value("${libra.security.login-rate-limit.max-attempts-per-account:5}")
                    int maxAttemptsPerAccount,
            @Value("${libra.security.login-rate-limit.max-attempts-per-ip:15}")
                    int maxAttemptsPerIp,
            @Value("${libra.security.login-rate-limit.max-tracked-entries:4096}")
                    int maxTrackedEntries) {
        Clock clock = clockProvider.getIfAvailable(Clock::systemDefaultZone);
        return new LoginRateLimiter(
                clock, windowSeconds, maxAttemptsPerAccount, maxAttemptsPerIp, maxTrackedEntries);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http, LoginRateLimiter loginRateLimiter) throws Exception {
        JsonSecurityResponseWriter responseWriter = new JsonSecurityResponseWriter();
        RestAuthenticationEntryPoint authenticationEntryPoint =
                new RestAuthenticationEntryPoint(responseWriter);
        RestAccessDeniedHandler accessDeniedHandler = new RestAccessDeniedHandler(responseWriter);
        LoginRateLimitFilter rateLimitFilter =
                new LoginRateLimitFilter(loginRateLimiter, responseWriter);

        http
                .csrf(Customizer.withDefaults())
                .httpBasic(AbstractHttpConfigurer::disable)
                .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .formLogin(form -> form
                        .loginProcessingUrl("/api/auth/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .successHandler((request, response, authentication) -> {
                            loginRateLimiter.recordSuccess(
                                    request.getRemoteAddr(), request.getParameter("email"));
                            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
                        })
                        .failureHandler((request, response, exception) -> {
                            loginRateLimiter.recordFailure(
                                    request.getRemoteAddr(), request.getParameter("email"));
                            responseWriter.writeError(
                                    response,
                                    HttpStatus.UNAUTHORIZED,
                                    "INVALID_CREDENTIALS",
                                    "Invalid email or password.");
                        }))
                .logout(logout -> logout
                        .logoutUrl("/api/auth/logout")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((request, response, authentication) ->
                                response.setStatus(HttpServletResponse.SC_NO_CONTENT)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                HttpMethod.GET,
                                "/",
                                "/index.html",
                                "/assets/**",
                                "/favicon.ico",
                                "/favicon.svg",
                                "/api/health",
                                "/api/health/db",
                                "/api/auth/csrf")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/me")
                        .authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/auth/logout")
                        .authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/books", "/api/books/**")
                        .hasAnyRole("STUDENT", "LIBRARIAN")
                        .requestMatchers(HttpMethod.POST, "/api/books", "/api/books/**")
                        .hasRole("LIBRARIAN")
                        .requestMatchers(HttpMethod.PUT, "/api/books/**")
                        .hasRole("LIBRARIAN")
                        .requestMatchers(HttpMethod.PATCH, "/api/books/**")
                        .hasRole("LIBRARIAN")
                        .requestMatchers(HttpMethod.DELETE, "/api/books/**")
                        .hasRole("LIBRARIAN")
                        .requestMatchers(HttpMethod.PATCH, "/api/students/me/preferences")
                        .hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/reading-insights/me")
                        .hasRole("STUDENT")
                        .requestMatchers("/api/students", "/api/students/**")
                        .hasRole("LIBRARIAN")
                        .requestMatchers(HttpMethod.GET, "/api/loans/me")
                        .hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/student/dashboard")
                        .hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/recommendations")
                        .hasRole("STUDENT")
                        .requestMatchers(HttpMethod.POST, "/api/reservations")
                        .hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/reservations/me")
                        .hasRole("STUDENT")
                        .requestMatchers(HttpMethod.DELETE, "/api/reservations/**")
                        .hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/reservations")
                        .hasRole("LIBRARIAN")
                        .requestMatchers(HttpMethod.GET, "/api/notifications/me")
                        .hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/analytics")
                        .hasRole("LIBRARIAN")
                        .requestMatchers("/api/loans", "/api/loans/**")
                        .hasRole("LIBRARIAN")
                        .anyRequest()
                        .authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler));

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
