package com.familytree.person;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record DuplicateGroup(List<Long> personIds, String reason) {
}
