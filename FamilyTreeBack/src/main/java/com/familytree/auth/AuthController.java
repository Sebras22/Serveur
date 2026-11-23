package com.familytree.auth;

import com.familytree.auth.AuthService.Session;
import com.familytree.config.ClientIp;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.*;
import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String COOKIE = "ft_refresh";

    private final AuthService auth;
    private final ClientIp clientIp;
    private final boolean secureCookie;

    public AuthController(AuthService auth, ClientIp clientIp, @Value("${app.cookie-secure}") boolean secureCookie) {
        this.auth = auth;
        this.clientIp = clientIp;
        this.secureCookie = secureCookie;
    }

    @GetMapping("/config")
    public Map<String, Object> config() {
        return Map.of("googleEnabled", auth.googleEnabled(), "googleClientId", auth.googleClientId(),
                "registrationOpen", auth.registrationOpen());
    }

    @PostMapping("/register")
    public AuthResponse register(@Valid @RequestBody RegisterRequest req, HttpServletResponse response) {
        return reply(auth.register(req), response);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest request, HttpServletResponse response) {
        return reply(auth.login(req, clientIp.resolve(request)), response);
    }

    @PostMapping("/google")
    public AuthResponse google(@Valid @RequestBody GoogleRequest req,
                               @RequestHeader(value = "Accept-Language", required = false) String lang,
                               HttpServletResponse response) {
        return reply(auth.loginWithGoogle(req, lang != null && lang.toLowerCase().startsWith("en") ? "en" : "fr"), response);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@CookieValue(name = COOKIE, required = false) String token, HttpServletResponse response) {
        try {
            return reply(auth.refresh(token), response);
        } catch (RuntimeException e) {
            clear(response);
            throw e;
        }
    }

    @PostMapping("/logout")
    public void logout(@CookieValue(name = COOKIE, required = false) String token, HttpServletResponse response) {
        auth.logout(token);
        clear(response);
    }

    private AuthResponse reply(Session session, HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(COOKIE, session.refreshToken())
                .httpOnly(true).secure(secureCookie).sameSite("Strict").path("/api/auth")
                .maxAge(auth.refreshTtl()).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return session.body();
    }

    private void clear(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(COOKIE, "")
                .httpOnly(true).secure(secureCookie).sameSite("Strict").path("/api/auth")
                .maxAge(Duration.ZERO).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
