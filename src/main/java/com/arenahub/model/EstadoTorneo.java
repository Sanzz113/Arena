package com.arenahub.model;

public enum EstadoTorneo {
    PROGRAMADO, EN_CURSO, FINALIZADO, CANCELADO;

    /** Un torneo "activo" reserva stock de material. */
    public boolean isActivo() {
        return this == PROGRAMADO || this == EN_CURSO;
    }
}
