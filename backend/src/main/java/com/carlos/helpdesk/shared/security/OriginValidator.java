package com.carlos.helpdesk.shared.security;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

// Segunda barreira contra CSRF nos endpoints que usam o cookie de refresh.
@Component
@RequiredArgsConstructor
public class OriginValidator {

    private final CorsProperties cors;

    public void check(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        if (origin != null && !cors.allowedOrigins().contains(origin)) {
            throw new AccessDeniedException("Origem não permitida: " + origin);
        }
    }
}
