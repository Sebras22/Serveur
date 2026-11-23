package com.familytree;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RefreshTokenApiTest extends IntegrationTestSupport {

    private Cookie registerAndGetCookie() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/register")
                        .contentType("application/json").content(registerBody(java.util.UUID.randomUUID() + "@example.test")))
                .andExpect(status().isOk())
                .andReturn();
        Cookie cookie = result.getResponse().getCookie("ft_refresh");
        assertNotNull(cookie);
        return cookie;
    }

    @Test
    void refreshCookieIsHttpOnlyStrictAndScopedToAuth() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/register")
                        .contentType("application/json").content(registerBody(java.util.UUID.randomUUID() + "@example.test")))
                .andReturn();
        String header = result.getResponse().getHeader("Set-Cookie");
        assertNotNull(header);
        assertTrue(header.contains("HttpOnly"));
        assertTrue(header.contains("SameSite=Strict"));
        assertTrue(header.contains("Path=/api/auth"));
    }

    @Test
    void refreshRotatesTheToken() throws Exception {
        Cookie first = registerAndGetCookie();
        MvcResult result = mvc.perform(post("/api/auth/refresh").cookie(first)).andExpect(status().isOk()).andReturn();
        Cookie second = result.getResponse().getCookie("ft_refresh");
        assertNotNull(second);
        assertNotEquals(first.getValue(), second.getValue());
        mvc.perform(post("/api/auth/refresh").cookie(second)).andExpect(status().isOk());
    }

    @Test
    void reusingAnOldTokenRevokesTheWholeFamily() throws Exception {
        Cookie first = registerAndGetCookie();
        MvcResult result = mvc.perform(post("/api/auth/refresh").cookie(first)).andExpect(status().isOk()).andReturn();
        Cookie second = result.getResponse().getCookie("ft_refresh");
        assertNotNull(second);
        mvc.perform(post("/api/auth/refresh").cookie(first)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").cookie(second)).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshWithoutCookieOrWithGarbageIsRejected() throws Exception {
        mvc.perform(post("/api/auth/refresh")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").cookie(new Cookie("ft_refresh", "n-importe-quoi")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesTheToken() throws Exception {
        Cookie cookie = registerAndGetCookie();
        mvc.perform(post("/api/auth/logout").cookie(cookie)).andExpect(status().isOk());
        assertEquals(401, mvc.perform(post("/api/auth/refresh").cookie(cookie)).andReturn().getResponse().getStatus());
    }
}
