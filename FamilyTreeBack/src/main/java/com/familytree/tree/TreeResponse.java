package com.familytree.tree;

import com.familytree.share.ShareMode;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record TreeResponse(Long id, String name, Role role, ShareMode shareMode, long personCount, Long selfPersonId) {
}
