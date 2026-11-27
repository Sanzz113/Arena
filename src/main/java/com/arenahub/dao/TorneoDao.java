package com.arenahub.dao;

import com.arenahub.model.EstadoTorneo;
import com.arenahub.model.Torneo;

import java.util.List;
import java.util.Optional;

public interface TorneoDao extends CrudDao<Torneo> {

    Optional<Torneo> findByIdForUpdate(long id);

    List<Torneo> findBySala(long salaId);

    boolean updateEstado(long id, EstadoTorneo estado);
}
