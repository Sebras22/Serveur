package com.familytree.comment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record CommentRequest(@NotBlank @Size(max = 2000) String content) {
}
