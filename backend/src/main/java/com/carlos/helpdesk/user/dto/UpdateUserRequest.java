package com.carlos.helpdesk.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Usado tanto pelo admin (PUT /users/{id}) quanto pelo próprio usuário (PUT /me)
public record UpdateUserRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 120) String jobTitle,
        @Size(max = 30) String phone) {}
