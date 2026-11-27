package com.arenahub.dao;

import java.util.List;
import java.util.Optional;

/** Operaciones CRUD básicas de cualquier DAO. */
public interface CrudDao<T> {
    List<T> findAll();

    Optional<T> findById(long id);

    /** Inserta y devuelve la entidad con el id generado. */
    T insert(T entity);

    /** @return true si se actualizó alguna fila */
    boolean update(T entity);

    /** @return true si se borró alguna fila */
    boolean delete(long id);
}
