package com.carlos.helpdesk.user.dto;

import com.carlos.helpdesk.shared.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Email @Size(max = 254) String email,
        @StrongPassword String password,
        @Size(max = 120) String jobTitle,
        @Size(max = 30) String phone) {}
