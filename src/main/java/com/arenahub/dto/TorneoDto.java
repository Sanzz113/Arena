package com.arenahub.dto;

import com.arenahub.model.EstadoTorneo;
import java.time.LocalDateTime;

public record TorneoDto(Long id, String nombre, String juego, LocalDateTime fecha, Integer duracionMin,
                        Integer maxParticipantes, Long salaId, String salaNombre, EstadoTorneo estado,
                        Integer inscritos, Integer plazasLibres) { }
