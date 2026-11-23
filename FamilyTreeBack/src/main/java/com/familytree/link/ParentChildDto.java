package com.familytree.link;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record ParentChildDto(Long id, Long parentId, Long childId, LinkType linkType) {
    public static ParentChildDto from(ParentChild pc) {
        return new ParentChildDto(pc.getId(), pc.getParentId(), pc.getChildId(), pc.getLinkType());
    }
}
