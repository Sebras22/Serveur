package com.familytree.share;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record ShareRequest(@NotNull ShareMode mode, @Size(min = 6, max = 100) String password) {
}
