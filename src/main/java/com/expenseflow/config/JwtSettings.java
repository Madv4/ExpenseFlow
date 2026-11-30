package com.expenseflow.config;

import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "security.jwt")
public record JwtSettings(
    @NotBlank String secret, @Min(60) @Max(3600) long ttlSeconds, @NotBlank String issuer) {}
