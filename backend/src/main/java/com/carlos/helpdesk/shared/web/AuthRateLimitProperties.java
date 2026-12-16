package com.carlos.helpdesk.shared.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.rate-limit.auth")
public record AuthRateLimitProperties(
        @Positive int capacity, @NotNull Duration period) {}
