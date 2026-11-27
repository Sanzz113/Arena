package com.arenahub.service;

import com.arenahub.dao.TransactionManager;

import java.util.function.Supplier;

/** Utilidades de test compartidas por los tests de servicio. */
final class Fakes {

    private Fakes() { }

    /** TransactionManager que ejecuta el trabajo directamente (sin BD) para tests unitarios con mocks. */
    static TransactionManager passthroughTx() {
        return new TransactionManager(null) {
            @Override
            public <R> R transactional(Supplier<R> work) {
                return work.get();
            }
        };
    }
}
