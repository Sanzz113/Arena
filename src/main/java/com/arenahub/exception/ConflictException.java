package com.arenahub.exception;

/** Violación de una regla de negocio o de integridad (HTTP 409). */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
