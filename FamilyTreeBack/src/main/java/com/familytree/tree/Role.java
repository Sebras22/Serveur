package com.familytree.tree;

public enum Role {
    VIEWER, EDITOR, OWNER;

    public boolean atLeast(Role other) {
        return ordinal() >= other.ordinal();
    }
}
