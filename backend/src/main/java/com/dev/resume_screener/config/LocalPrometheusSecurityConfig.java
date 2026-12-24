package com.dev.resume_screener.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Local-only security chain that allows Prometheus to scrape /actuator/prometheus
 * when running with SPRING_PROFILES_ACTIVE=local (e.g., via docker-compose.yml).
 * In production (default profile), /actuator/prometheus remains protected by SecurityConfig.
 */
@Configuration(proxyBeanMethods = false)
@Profile("local")
public class LocalPrometheusSecurityConfig {

    @Bean
    @Order(1)
    public SecurityFilterChain localPrometheusSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/actuator/prometheus")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());

        return http.build();
    }
}
