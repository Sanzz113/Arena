package com.arenahub.service;

import com.arenahub.exception.ValidationException;

import java.util.regex.Pattern;

/** Validaciones de entrada reutilizables por los servicios. */
final class Validations {

    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");

    private Validations() { }

    static String text(String field, String value, int min, int max) {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException("El campo '" + field + "' es obligatorio");
        }
        String v = value.trim();
        if (v.length() < min || v.length() > max) {
            throw new ValidationException("El campo '" + field + "' debe tener entre " + min + " y " + max + " caracteres");
        }
        return v;
    }

    static int range(String field, Integer value, int min, int max) {
        if (value == null) {
            throw new ValidationException("El campo '" + field + "' es obligatorio");
        }
        if (value < min || value > max) {
            throw new ValidationException("El campo '" + field + "' debe estar entre " + min + " y " + max);
        }
        return value;
    }

    static String email(String value) {
        String v = text("email", value, 5, 120).toLowerCase();
        if (!EMAIL.matcher(v).matches()) {
            throw new ValidationException("El email no tiene un formato válido");
        }
        return v;
    }

    static long required(String field, Long value) {
        if (value == null) {
            throw new ValidationException("El campo '" + field + "' es obligatorio");
        }
        return value;
    }
}
