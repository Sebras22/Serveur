package com.familytree.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record AuthResponse(String accessToken, long expiresIn, UserDto user) {
}
