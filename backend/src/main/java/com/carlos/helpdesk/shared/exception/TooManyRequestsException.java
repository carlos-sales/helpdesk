package com.carlos.helpdesk.shared.exception;

import lombok.Getter;

@Getter
public class TooManyRequestsException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyRequestsException(long retryAfterSeconds) {
        super("Limite de requisições excedido.");
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
