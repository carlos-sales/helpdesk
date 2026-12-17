package com.carlos.helpdesk.user.dto;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String name,
        String email,
        String jobTitle,
        String phone,
        boolean active,
        boolean emailVerified,
        Instant lastLoginAt,
        Instant createdAt) {}
