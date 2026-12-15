package com.libra.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides the authoritative library clock configured for {@code Asia/Kolkata}.
 */
@Configuration
public class ClockConfig {

    public static final ZoneId LIBRARY_ZONE = ZoneId.of("Asia/Kolkata");

    @Bean
    public Clock libraryClock() {
        return Clock.system(LIBRARY_ZONE);
    }
}
