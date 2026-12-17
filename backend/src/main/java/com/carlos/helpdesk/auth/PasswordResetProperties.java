package com.carlos.helpdesk.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.password-reset")
public record PasswordResetProperties(
        @NotBlank String linkBaseUrl,
        @NotNull Duration tokenTtl,
        @NotBlank String mailFrom) {}
