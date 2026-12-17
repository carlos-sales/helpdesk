package com.carlos.helpdesk.shared.exception;

public class InvalidResetTokenException extends RuntimeException {
    public InvalidResetTokenException() {
        super("Link de redefinição inválido, usado ou expirado.");
    }
}
