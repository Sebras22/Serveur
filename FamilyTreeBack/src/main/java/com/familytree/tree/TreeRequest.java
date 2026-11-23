package com.familytree.tree;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record TreeRequest(@NotBlank @Size(max = 255) String name) {
}
