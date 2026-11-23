package com.familytree.comment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record CommentDto(Long id, Long personId, String authorName, boolean mine, String content, Instant createdAt) {
}
