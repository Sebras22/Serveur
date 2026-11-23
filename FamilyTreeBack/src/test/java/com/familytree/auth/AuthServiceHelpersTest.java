package com.familytree.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class AuthServiceHelpersTest {

    @Test
    void hashIsDeterministicHexSha256() {
        assertEquals(AuthService.hash("token"), AuthService.hash("token"));
        assertEquals(64, AuthService.hash("token").length());
        assertNotEquals(AuthService.hash("token"), AuthService.hash("Token"));
    }

    @Test
    void localeFallsBackToFrench() {
        assertEquals("en", AuthService.normalizeLocale("EN"));
        assertEquals("fr", AuthService.normalizeLocale("de"));
        assertEquals("fr", AuthService.normalizeLocale(null));
    }
}
