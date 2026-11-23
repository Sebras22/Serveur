package com.familytree.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ClientIp {

    private final String proxy;

    public ClientIp(@Value("${app.trusted-proxy:none}") String proxy) {
        this.proxy = proxy.trim().toLowerCase();
    }

    public String resolve(HttpServletRequest request) {
        String forwarded = switch (proxy) {
            case "cloudflare" -> clean(request.getHeader("CF-Connecting-IP"));
            case "tailscale" -> lastOf(request.getHeader("X-Forwarded-For"));
            default -> null;
        };
        return forwarded != null ? forwarded : request.getRemoteAddr();
    }

    private static String lastOf(String header) {
        if (header == null) {
            return null;
        }
        String[] parts = header.split(",");
        return clean(parts[parts.length - 1]);
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() || trimmed.length() > 64 ? null : trimmed;
    }
}
