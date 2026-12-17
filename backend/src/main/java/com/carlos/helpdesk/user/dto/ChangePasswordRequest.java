package com.carlos.helpdesk.user.dto;

import com.carlos.helpdesk.shared.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank @Size(max = 128) String currentPassword,
        @StrongPassword String newPassword) {}
