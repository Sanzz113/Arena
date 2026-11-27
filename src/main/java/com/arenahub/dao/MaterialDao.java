package com.arenahub.dao;

import com.arenahub.model.Material;

import java.util.Optional;

public interface MaterialDao extends CrudDao<Material> {

    /** Igual que findById pero bloqueando la fila (SELECT ... FOR UPDATE) dentro de una transacción. */
    Optional<Material> findByIdForUpdate(long id);

    /** Unidades de este material reservadas por torneos activos (PROGRAMADO / EN_CURSO). */
    int cantidadAsignadaActiva(long materialId);
}
