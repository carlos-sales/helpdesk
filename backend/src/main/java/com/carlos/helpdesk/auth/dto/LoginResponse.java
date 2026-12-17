package com.carlos.helpdesk.auth.dto;

public record LoginResponse(String accessToken, String tokenType, long expiresIn) {}
