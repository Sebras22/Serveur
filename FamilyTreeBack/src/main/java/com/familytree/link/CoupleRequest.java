package com.familytree.link;

import com.familytree.common.PartialDateDto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record CoupleRequest(
        @NotNull Long person1Id,
        @NotNull Long person2Id,
        CoupleType type,
        @Valid PartialDateDto start,
        @Size(max = 255) String startPlace,
        @Valid PartialDateDto end,
        EndReason endReason) {
}
