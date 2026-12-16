package com.libra.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables scheduled background maintenance outside WebMvc slice tests.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
