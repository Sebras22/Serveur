package com.familytree.link;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record ParentChildRequest(@NotNull Long parentId, @NotNull Long childId, LinkType linkType) {
}
