package com.familytree.link;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record TreeLinks(List<ParentChildDto> parentChild, List<CoupleDto> couples, List<RelationDto> relations) {
}
