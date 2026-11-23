package com.familytree.link;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record RelationDto(Long id, Long personId, Long relatedId, RelationType type, String note) {
    public static RelationDto from(PersonRelation r) {
        return new RelationDto(r.getId(), r.getPersonId(), r.getRelatedId(), r.getType(), r.getNote());
    }
}
