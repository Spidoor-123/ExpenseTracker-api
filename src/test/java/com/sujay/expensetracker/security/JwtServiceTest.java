package com.sujay.expensetracker.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-key-that-is-at-least-32-bytes";
    private final UserPrincipal user = new UserPrincipal(1L, "alice@example.com", "hash", "USER");

    @Test
    void generatedTokenIsValidAndCarriesEmailAsSubject() {
        JwtService jwtService = new JwtService(SECRET, 60_000);

        String token = jwtService.generateToken(user);

        assertThat(jwtService.extractValidSubject(token)).contains("alice@example.com");
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService jwtService = new JwtService(SECRET, -1_000);

        String token = jwtService.generateToken(user);

        assertThat(jwtService.extractValidSubject(token)).isEmpty();
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService jwtService = new JwtService(SECRET, 60_000);
        String token = jwtService.generateToken(user);
        String[] parts = token.split("\\.");
        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"mallory@example.com\"}".getBytes(StandardCharsets.UTF_8));

        String tampered = parts[0] + "." + forgedPayload + "." + parts[2];

        assertThat(jwtService.extractValidSubject(tampered)).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        JwtService jwtService = new JwtService(SECRET, 60_000);
        String foreign = Jwts.builder()
                .subject("alice@example.com")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor("another-secret-key-that-is-also-32-bytes-long".getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThat(jwtService.extractValidSubject(foreign)).isEmpty();
    }

    @Test
    void garbageTokenIsRejected() {
        JwtService jwtService = new JwtService(SECRET, 60_000);

        assertThat(jwtService.extractValidSubject("not-a-jwt")).isEmpty();
        assertThat(jwtService.extractValidSubject("")).isEmpty();
    }

    @Test
    void shortSecretFailsFast() {
        assertThatThrownBy(() -> new JwtService("too-short", 60_000))
                .isInstanceOf(IllegalStateException.class);
    }
}
