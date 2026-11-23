package com.familytree.gedcom;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record ImportResult(Long treeId, int persons, int couples, int parentLinks) {
}
