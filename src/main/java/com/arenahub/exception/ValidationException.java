package com.arenahub.exception;

/** Datos de entrada inválidos (HTTP 400). */
public class ValidationException extends RuntimeException {
    public ValidationException(String message) {
        super(message);
    }
}
