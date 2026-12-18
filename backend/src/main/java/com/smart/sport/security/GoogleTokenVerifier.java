package com.smart.sport.security;

import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

@Component
public class GoogleTokenVerifier {

    private static final Set<String> ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");

    private final String clientId;
    private final NimbusJwtDecoder decoder;

    public GoogleTokenVerifier(@Value("${app.google-client-id}") String clientId) {
        this.clientId = clientId;
        decoder = NimbusJwtDecoder.withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs").build();
        decoder.setJwtValidator(validator(clientId));
    }

    static OAuth2TokenValidator<Jwt> validator(String clientId) {
        return new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                new JwtClaimValidator<Object>("iss", iss -> iss != null && ISSUERS.contains(iss.toString())),
                new JwtClaimValidator<List<String>>("aud", aud -> aud != null && aud.contains(clientId)),
                // Email chua xac minh co the la email cua nguoi khac
                new JwtClaimValidator<Object>("email_verified", v -> v != null && "true".equals(v.toString())));
    }

    public String verifyAndGetEmail(String idToken) {
        // Thieu client id thi khong the kiem tra token duoc cap cho ung dung nao
        if (clientId.isBlank()) {
            throw new IllegalStateException("GOOGLE_CLIENT_ID chua duoc cau hinh");
        }
        return decoder.decode(idToken).getClaimAsString("email");
    }
}
