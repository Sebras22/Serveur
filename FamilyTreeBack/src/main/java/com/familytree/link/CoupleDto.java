package com.familytree.link;

import com.familytree.common.PartialDateDto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record CoupleDto(
        Long id,
        Long person1Id,
        Long person2Id,
        CoupleType type,
        PartialDateDto start,
        String startPlace,
        PartialDateDto end,
        EndReason endReason) {
    public static CoupleDto from(Couple c) {
        return new CoupleDto(c.getId(), c.getPerson1Id(), c.getPerson2Id(), c.getType(),
                PartialDateDto.from(c.getStart()), c.getStartPlace(), PartialDateDto.from(c.getEnd()),
                c.getEndReason());
    }
}
