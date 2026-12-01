package com.bolsauda.backend.security;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String TEST_SECRET = "bolsauda-test-secret-key-at-least-32-bytes";

    @Test
    void generatesAndExtractsUserIdAndEmail() {
        JwtService jwtService = new JwtService(TEST_SECRET, 3600_000L);
        UUID userId = UUID.randomUUID();
        String email = "owner@bolsauda.in";

        String token = jwtService.generateToken(userId, email);

        assertThat(jwtService.isTokenValid(token)).isTrue();
        assertThat(jwtService.extractUserId(token)).isEqualTo(userId);
        assertThat(jwtService.extractEmail(token)).isEqualTo(email);
    }

    @Test
    void rejectsTokenWithDifferentSignature() {
        JwtService signer = new JwtService(TEST_SECRET, 3600_000L);
        JwtService verifier = new JwtService("another-test-secret-key-at-least-32-bytes", 3600_000L);

        String token = signer.generateToken(UUID.randomUUID(), "owner@bolsauda.in");

        assertThat(verifier.isTokenValid(token)).isFalse();
    }

    @Test
    void rejectsExpiredToken() {
        JwtService jwtService = new JwtService(TEST_SECRET, -1000L);

        String token = jwtService.generateToken(UUID.randomUUID(), "owner@bolsauda.in");

        assertThat(jwtService.isTokenValid(token)).isFalse();
    }
}
