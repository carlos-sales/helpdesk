package com.carlos.helpdesk.auth.dto;

import com.carlos.helpdesk.shared.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank @Size(max = 100) String token,
        @StrongPassword String newPassword) {}
