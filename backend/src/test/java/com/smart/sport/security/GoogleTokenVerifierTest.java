package com.smart.sport.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class GoogleTokenVerifierTest {

    @Test
    void onlyAcceptsVerifiedEmails() {
        assertThat(rejected(true)).isFalse();
        assertThat(rejected("true")).isFalse();
        assertThat(rejected(false)).isTrue();
        assertThat(rejected(null)).isTrue();
    }

    private static boolean rejected(Object emailVerified) {
        Jwt.Builder token = Jwt.withTokenValue("x").header("alg", "RS256")
                .issuer("https://accounts.google.com").audience(List.of("shop"))
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).claim("email", "a@b.c");
        if (emailVerified != null) {
            token.claim("email_verified", emailVerified);
        }
        return GoogleTokenVerifier.validator("shop").validate(token.build()).hasErrors();
    }
}
