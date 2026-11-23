package com.familytree.history;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record HistoryDto(Long id, String entityType, Long entityId, String action, String label,
                         String userName, Instant createdAt) {
}
