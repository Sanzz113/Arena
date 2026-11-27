package com.arenahub.model;

import java.time.LocalDateTime;

public record Torneo(Long id, String nombre, String juego, LocalDateTime fecha, int duracionMin,
                     int maxParticipantes, long salaId, EstadoTorneo estado) {

    public LocalDateTime fin() {
        return fecha.plusMinutes(duracionMin);
    }
}
