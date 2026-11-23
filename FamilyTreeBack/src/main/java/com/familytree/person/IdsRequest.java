package com.familytree.person;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record IdsRequest(@NotEmpty @Size(max = 1000) List<Long> ids) {
}
