package com.familytree.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record ProfileRequest(@NotBlank @Size(max = 120) String displayName, @Size(max = 5) String locale) {
}
