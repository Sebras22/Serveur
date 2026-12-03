package com.familytree.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientIpTest {

    private MockHttpServletRequest request(String remote) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remote);
        return request;
    }

    @Test
    void noProxyIgnoresForwardingHeaders() {
        MockHttpServletRequest request = request("127.0.0.1");
        request.addHeader("CF-Connecting-IP", "9.9.9.9");
        request.addHeader("X-Forwarded-For", "8.8.8.8");
        assertEquals("127.0.0.1", new ClientIp("none").resolve(request));
    }

    @Test
    void cloudflareUsesItsHeader() {
        MockHttpServletRequest request = request("127.0.0.1");
        request.addHeader("CF-Connecting-IP", "9.9.9.9");
        request.addHeader("X-Forwarded-For", "8.8.8.8");
        assertEquals("9.9.9.9", new ClientIp("cloudflare").resolve(request));
    }

    @Test
    void cloudflareFallsBackToRemoteAddress() {
        assertEquals("127.0.0.1", new ClientIp("cloudflare").resolve(request("127.0.0.1")));
    }

    @Test
    void nginxUsesTheRealIpHeaderOnly() {
        MockHttpServletRequest request = request("172.18.0.4");
        request.addHeader("X-Real-IP", "192.168.1.20");
        request.addHeader("X-Forwarded-For", "8.8.8.8");
        request.addHeader("CF-Connecting-IP", "9.9.9.9");
        assertEquals("192.168.1.20", new ClientIp("nginx").resolve(request));
    }

    @Test
    void blankOrOversizedValuesAreIgnored() {
        MockHttpServletRequest request = request("127.0.0.1");
        request.addHeader("CF-Connecting-IP", "   ");
        assertEquals("127.0.0.1", new ClientIp("cloudflare").resolve(request));
        MockHttpServletRequest oversized = request("127.0.0.1");
        oversized.addHeader("CF-Connecting-IP", "x".repeat(65));
        assertEquals("127.0.0.1", new ClientIp("cloudflare").resolve(oversized));
    }

    @Test
    void unknownModeBehavesLikeNone() {
        MockHttpServletRequest request = request("127.0.0.1");
        request.addHeader("X-Forwarded-For", "8.8.8.8");
        assertEquals("127.0.0.1", new ClientIp("autre").resolve(request));
    }
}
