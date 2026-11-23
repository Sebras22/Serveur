package com.familytree.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record UserDto(Long id, String email, String displayName, String locale, boolean hasPassword) {
    public static UserDto from(AppUser u) {
        return new UserDto(u.getId(), u.getEmail(), u.getDisplayName(), u.getLocale(), u.getPasswordHash() != null);
    }
}
