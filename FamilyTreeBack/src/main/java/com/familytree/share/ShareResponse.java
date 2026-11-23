package com.familytree.share;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record ShareResponse(ShareMode mode, String token, String url) {
}
