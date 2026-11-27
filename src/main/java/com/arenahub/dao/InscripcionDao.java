package com.arenahub.dao;

import com.arenahub.model.Jugador;

import java.util.List;

public interface InscripcionDao {

    void insert(long torneoId, long jugadorId);

    boolean delete(long torneoId, long jugadorId);

    boolean exists(long torneoId, long jugadorId);

    int countByTorneo(long torneoId);

    List<Jugador> findJugadoresByTorneo(long torneoId);
}
