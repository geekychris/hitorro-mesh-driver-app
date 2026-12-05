/*
 * Copyright (c) 2006-2026 Chris Collins
 */
package com.hitorro.mesh.driver.app.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * HITORRO-20: every endpoint except health (and the static UI shell) requires the shared API token.
 *
 * <p>Send it as {@code Authorization: Bearer <token>}, or as the password of HTTP Basic auth (any user
 * name) so a browser can use its native prompt. Configure with {@code hitorro.mesh.security.token}
 * (env {@code HITORRO_MESH_SECURITY_TOKEN}). If no token is configured a random one is generated at
 * startup and logged once, so a fresh checkout is never open. There is no "auth off" switch.
 */
@Configuration
public class ApiTokenSecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(ApiTokenSecurityConfig.class);

    @Bean
    SecurityFilterChain meshSecurityFilterChain(HttpSecurity http,
            @Value("${hitorro.mesh.security.token:}") String configured) throws Exception {
        String token = configured == null ? "" : configured.strip();
        if (token.isEmpty()) {
            byte[] b = new byte[32];
            new SecureRandom().nextBytes(b);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
            log.warn("hitorro.mesh.security.token is not set; generated a one-time API token for this run: {}"
                    + " (set HITORRO_MESH_SECURITY_TOKEN to choose your own)", token);
        }
        BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
        entryPoint.setRealmName("hitorro-mesh");
        final byte[] expected = token.getBytes(StandardCharsets.UTF_8);
        http.csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e.authenticationEntryPoint(entryPoint))   // 401 + Basic challenge
            .formLogin(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(a -> a
                // The container's /error forward carries no security context (stateless), so without this an
                // authenticated 404/500 is rewritten to 401. The first dispatch is still authenticated.
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/", "/ui", "/ui/**", "/favicon.ico").permitAll()
                .anyRequest().authenticated())
            .addFilterBefore(new TokenFilter(expected), AuthorizationFilter.class);
        return http.build();
    }

    /** Authenticates a request whose Bearer token or Basic password equals the configured token. */
    static final class TokenFilter extends OncePerRequestFilter {
        private final byte[] expected;

        TokenFilter(byte[] expected) { this.expected = expected; }

        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                throws ServletException, IOException {
            String presented = presentedToken(req.getHeader("Authorization"));
            if (presented != null && MessageDigest.isEqual(
                    presented.getBytes(StandardCharsets.UTF_8), expected)) {
                SecurityContextHolder.getContext().setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated("mesh-api", null,
                                AuthorityUtils.createAuthorityList("ROLE_MESH_API")));
            }
            chain.doFilter(req, res);
        }

        private static String presentedToken(String header) {
            if (header == null) return null;
            if (header.regionMatches(true, 0, "Bearer ", 0, 7)) return header.substring(7).strip();
            if (header.regionMatches(true, 0, "Basic ", 0, 6)) {
                try {
                    String decoded = new String(Base64.getDecoder().decode(header.substring(6).strip()),
                            StandardCharsets.UTF_8);
                    int i = decoded.indexOf(':');
                    return i < 0 ? null : decoded.substring(i + 1);
                } catch (IllegalArgumentException e) {
                    return null;
                }
            }
            return null;
        }
    }
}
