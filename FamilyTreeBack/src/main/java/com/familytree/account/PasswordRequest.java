package com.familytree.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record PasswordRequest(String currentPassword, @NotBlank @Size(min = 8, max = 100) String newPassword) {
}
