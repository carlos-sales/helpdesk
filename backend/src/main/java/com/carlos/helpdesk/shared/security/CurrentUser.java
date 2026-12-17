package com.carlos.helpdesk.shared.security;

import java.util.UUID;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

// Dados do usuário autenticado, lidos do JWT da requisição atual.
@Component
public class CurrentUser {

    public UUID userId() {
        return UUID.fromString(jwt().getSubject());
    }

    // ADR-0001: a organização vem SEMPRE do token, nunca do corpo ou da URL
    public UUID organizationId() {
        return UUID.fromString(jwt().getClaimAsString("org"));
    }

    public boolean hasPermission(String code) {
        return authentication().getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals(code));
    }

    private Jwt jwt() {
        if (authentication() instanceof JwtAuthenticationToken token) {
            return token.getToken();
        }
        throw new AuthenticationCredentialsNotFoundException("Usuário não autenticado");
    }

    private Authentication authentication() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            throw new AuthenticationCredentialsNotFoundException("Usuário não autenticado");
        }
        return auth;
    }
}
