package com.bolsauda.backend.exception;

public class InactiveOwnerException extends RuntimeException {
    public InactiveOwnerException(String message) {
        super(message);
    }
}
