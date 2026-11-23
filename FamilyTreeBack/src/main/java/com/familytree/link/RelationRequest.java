package com.familytree.link;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record RelationRequest(
        @NotNull Long personId,
        @NotNull Long relatedId,
        @NotNull RelationType type,
        @Size(max = 255) String note) {
}
