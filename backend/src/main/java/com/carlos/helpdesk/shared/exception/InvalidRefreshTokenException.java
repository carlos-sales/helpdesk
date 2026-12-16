package com.carlos.helpdesk.shared.exception;

public class InvalidRefreshTokenException extends RuntimeException {
    public InvalidRefreshTokenException() {
        super("Refresh token inválido, expirado ou revogado.");
    }
}
