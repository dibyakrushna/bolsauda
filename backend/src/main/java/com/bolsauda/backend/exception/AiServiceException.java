package com.bolsauda.backend.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when communicating with the external FastAPI AI service fails
 * due to timeouts, connection errors, upstream HTTP errors, or invalid responses.
 */
public class AiServiceException extends RuntimeException {

    private final HttpStatus status;

    public AiServiceException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public AiServiceException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
