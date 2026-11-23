package com.familytree.person;

import com.familytree.link.LinkType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record RelateTo(@NotNull Long personId, @NotNull String kind, LinkType linkType) {
}
