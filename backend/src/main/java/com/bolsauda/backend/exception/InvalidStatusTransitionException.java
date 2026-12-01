package com.bolsauda.backend.exception;

/**
 * Thrown when an attempt is made to transition a quotation to an illegal status.
 * Example: trying to confirm an already-rejected quotation.
 */
public class InvalidStatusTransitionException extends RuntimeException {

    public InvalidStatusTransitionException(String message) {
        super(message);
    }
}
