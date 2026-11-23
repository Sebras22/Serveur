package com.familytree.person;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record BulkPersonsRequest(@NotEmpty @Size(max = 500) List<@Valid PersonRequest> persons) {
}
