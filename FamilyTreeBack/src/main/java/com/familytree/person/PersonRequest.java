package com.familytree.person;

import com.familytree.common.PartialDateDto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record PersonRequest(
        @NotBlank @Size(max = 120) String firstName,
        @Size(max = 255) String middleNames,
        @NotBlank @Size(max = 120) String lastName,
        @Size(max = 120) String birthName,
        @Size(max = 120) String nickname,
        @NotNull Sex sex,
        @Valid PartialDateDto birth,
        @Size(max = 255) String birthPlace,
        @Valid PartialDateDto death,
        @Size(max = 255) String deathPlace,
        boolean deceased,
        BirthKind birthKind,
        @Size(max = 40) String twinGroup,
        @Size(max = 255) String occupation,
        @Size(max = 5000) String biography,
        @Size(max = 500) String source,
        Reliability sourceReliability,
        @Valid RelateTo relateTo) {
}
