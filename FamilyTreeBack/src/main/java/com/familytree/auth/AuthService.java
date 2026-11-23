package com.familytree.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AuthService {

    public record Session(AuthResponse body, String refreshToken) {
    }

    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppUserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final GoogleVerifier google;
    private final AttemptLimiter limiter;
    private final Duration refreshTtl;
    private final String dummyHash;
    private final boolean registrationOpen;

    public AuthService(AppUserRepository users, RefreshTokenRepository refreshTokens, PasswordEncoder encoder,
                       JwtService jwt, GoogleVerifier google, AttemptLimiter limiter,
                       @Value("${app.jwt.refresh-days}") long refreshDays,
                       @Value("${app.registration-open}") boolean registrationOpen) {
        this.registrationOpen = registrationOpen;
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.jwt = jwt;
        this.google = google;
        this.limiter = limiter;
        this.refreshTtl = Duration.ofDays(refreshDays);
        this.dummyHash = encoder.encode("dummy-password-for-timing");
    }

    public Duration refreshTtl() {
        return refreshTtl;
    }

    public boolean googleEnabled() {
        return google.enabled();
    }

    public String googleClientId() {
        return google.clientId();
    }

    public boolean registrationOpen() {
        return registrationOpen || users.count() == 0;
    }

    private void requireRegistrationOpen() {
        if (!registrationOpen()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Les inscriptions sont fermées sur ce serveur");
        }
    }

    @Transactional
    public Session register(RegisterRequest req) {
        requireRegistrationOpen();
        String email = req.email().trim().toLowerCase();
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un compte existe déjà avec cet e-mail");
        }
        AppUser user = new AppUser(email, req.displayName().trim(), Instant.now());
        user.setPasswordHash(encoder.encode(req.password()));
        user.setLocale(normalizeLocale(req.locale()));
        return open(users.save(user));
    }

    @Transactional
    public Session login(LoginRequest req, String ip) {
        String email = req.email().trim().toLowerCase();
        String key = ip + "|" + email;
        limiter.check(key);
        AppUser user = users.findByEmailIgnoreCase(email).orElse(null);
        String hash = user != null && user.getPasswordHash() != null ? user.getPasswordHash() : dummyHash;
        boolean ok = encoder.matches(req.password(), hash) && user != null && user.getPasswordHash() != null;
        if (!ok) {
            limiter.failure(key);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou mot de passe incorrect");
        }
        limiter.success(key);
        return open(user);
    }

    @Transactional
    public Session loginWithGoogle(GoogleRequest req, String locale) {
        GoogleVerifier.Identity id = google.verify(req.credential());
        AppUser user = users.findByGoogleSub(id.sub()).orElse(null);
        if (user == null) {
            AppUser existing = users.findByEmailIgnoreCase(id.email()).orElse(null);
            if (existing != null) {
                if (!id.emailVerified()) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail Google non vérifié");
                }
                existing.setGoogleSub(id.sub());
                user = users.save(existing);
            } else {
                requireRegistrationOpen();
                if (!req.consent()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le consentement est requis");
                }
                user = new AppUser(id.email(), id.name(), Instant.now());
                user.setGoogleSub(id.sub());
                user.setLocale(normalizeLocale(locale));
                user = users.save(user);
            }
        }
        return open(user);
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public Session refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        RefreshToken token = refreshTokens.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (!token.isActive()) {
            refreshTokens.deleteByUserId(token.getUserId());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        token.revoke();
        AppUser user = users.findById(token.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return open(user);
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken != null && !rawToken.isBlank()) {
            refreshTokens.findByTokenHash(hash(rawToken)).ifPresent(RefreshToken::revoke);
        }
    }

    @Transactional
    public void logoutEverywhere(Long userId) {
        refreshTokens.deleteByUserId(userId);
    }

    private Session open(AppUser user) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(new RefreshToken(user.getId(), hash(raw), Instant.now().plus(refreshTtl)));
        AuthResponse body = new AuthResponse(jwt.accessToken(user), jwt.accessTtlSeconds(), UserDto.from(user));
        return new Session(body, raw);
    }

    static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String normalizeLocale(String locale) {
        return "en".equalsIgnoreCase(locale) ? "en" : "fr";
    }
}
