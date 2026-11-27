package com.arenahub.dto;

import java.util.List;

public record TorneoDetalleDto(TorneoDto torneo, List<JugadorDto> jugadores, List<AsignacionDto> material) { }
