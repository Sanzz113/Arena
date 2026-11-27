package com.arenahub.exception;

/** Una restricción de la BD (UNIQUE, FK, CHECK) ha sido violada. */
public class ConstraintViolationException extends DataAccessException {

    public enum Kind { DUPLICATE, FOREIGN_KEY, OTHER }

    private final Kind kind;

    public ConstraintViolationException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }

    public Kind getKind() {
        return kind;
    }
}
