package com.example.claims;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecurityConfig {
    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http
                // This localhost API is called directly by Postman using HTTP Basic.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> {})
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/claims/queue", "/api/claims/assigned",
                                "/api/claims/*/pickup", "/api/claims/*/request-info",
                                "/api/claims/*/decision").hasRole("STAFF")
                        .requestMatchers(HttpMethod.POST, "/api/claims", "/api/claims/*/respond")
                                .hasRole("CLAIMANT")
                        .requestMatchers("/api/claims/mine").hasRole("CLAIMANT")
                        .requestMatchers(HttpMethod.GET, "/api/claims/*").hasAnyRole("CLAIMANT", "STAFF")
                        .anyRequest().denyAll())
                .build();
    }

    @Bean
    InMemoryUserDetailsManager demoUsers() {
        var encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        String password = encoder.encode("demo123");
        return new InMemoryUserDetailsManager(
                User.withUsername("claimant").password(password).roles("CLAIMANT").build(),
                User.withUsername("claimant2").password(password).roles("CLAIMANT").build(),
                User.withUsername("officer").password(password).roles("STAFF").build(),
                User.withUsername("officer2").password(password).roles("STAFF").build());
    }
}
