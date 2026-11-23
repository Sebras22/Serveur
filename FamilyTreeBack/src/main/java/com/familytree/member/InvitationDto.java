package com.familytree.member;

import com.familytree.tree.Role;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record InvitationDto(Long id, String email, Role role, Instant expiresAt, String link) {
}
