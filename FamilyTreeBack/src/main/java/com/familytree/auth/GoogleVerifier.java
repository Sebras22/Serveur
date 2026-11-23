package com.familytree.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Component
public class GoogleVerifier {

    public record Identity(String sub, String email, boolean emailVerified, String name) {
    }

    private final String clientId;
    private final NimbusJwtDecoder decoder;

    public GoogleVerifier(@Value("${app.google.client-id}") String clientId) {
        this.clientId = clientId;
        this.decoder = NimbusJwtDecoder.withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs").build();
        OAuth2TokenValidator<Jwt> issuer = jwt -> {
            String iss = jwt.getIssuer() == null ? "" : jwt.getIssuer().toString();
            return iss.equals("https://accounts.google.com") || iss.equals("accounts.google.com")
                    ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Émetteur invalide", null));
        };
        OAuth2TokenValidator<Jwt> audience = jwt -> {
            List<String> aud = jwt.getAudience();
            return aud != null && aud.contains(clientId)
                    ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Audience invalide", null));
        };
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(), issuer, audience));
    }

    public boolean enabled() {
        return clientId != null && !clientId.isBlank();
    }

    public String clientId() {
        return clientId;
    }

    public Identity verify(String credential) {
        if (!enabled()) {
            throw new ResponseStatusException(HttpStatus.NOT_IMPLEMENTED, "Connexion Google non configurée");
        }
        try {
            Jwt jwt = decoder.decode(credential);
            String email = jwt.getClaimAsString("email");
            if (email == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jeton Google sans e-mail");
            }
            if (!Boolean.TRUE.equals(jwt.getClaim("email_verified"))) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail Google non vérifié");
            }
            String name = jwt.getClaimAsString("name");
            return new Identity(jwt.getSubject(), email.toLowerCase(),
                    Boolean.TRUE.equals(jwt.getClaim("email_verified")), name == null ? email : name);
        } catch (JwtException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jeton Google invalide");
        }
    }
}
