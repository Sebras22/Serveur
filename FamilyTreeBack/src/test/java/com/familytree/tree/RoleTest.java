package com.familytree.tree;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoleTest {

    @Test
    void ownerIsAtLeastEveryRole() {
        for (Role role : Role.values()) {
            assertTrue(Role.OWNER.atLeast(role));
        }
    }

    @Test
    void viewerCannotEditOrOwn() {
        assertTrue(Role.VIEWER.atLeast(Role.VIEWER));
        assertFalse(Role.VIEWER.atLeast(Role.EDITOR));
        assertFalse(Role.VIEWER.atLeast(Role.OWNER));
    }

    @Test
    void editorCannotOwn() {
        assertTrue(Role.EDITOR.atLeast(Role.VIEWER));
        assertFalse(Role.EDITOR.atLeast(Role.OWNER));
    }
}
