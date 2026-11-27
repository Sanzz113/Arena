package com.arenahub.dao;

import com.arenahub.model.AsignacionMaterial;

import java.util.List;

public interface AsignacionDao {

    /** Crea o actualiza la cantidad de un material en un torneo. */
    void upsert(long torneoId, long materialId, int cantidad);

    boolean delete(long torneoId, long materialId);

    int cantidadEnTorneo(long torneoId, long materialId);

    List<AsignacionMaterial> findByTorneo(long torneoId);
}
