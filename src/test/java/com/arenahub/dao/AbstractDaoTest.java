package com.arenahub.dao;

import org.junit.jupiter.api.BeforeEach;

import javax.sql.DataSource;

/** Cada test arranca con una BD limpia y todos los DAO reales conectados a ella. */
abstract class AbstractDaoTest {

    protected DataSource ds;
    protected TransactionManager tx;
    protected JdbcSalaDao salaDao;
    protected JdbcJugadorDao jugadorDao;
    protected JdbcMaterialDao materialDao;
    protected JdbcTorneoDao torneoDao;
    protected JdbcInscripcionDao inscripcionDao;
    protected JdbcAsignacionDao asignacionDao;

    @BeforeEach
    void initDatabase() {
        ds = TestDb.create();
        tx = new TransactionManager(ds);
        salaDao = new JdbcSalaDao(tx);
        jugadorDao = new JdbcJugadorDao(tx);
        materialDao = new JdbcMaterialDao(tx);
        torneoDao = new JdbcTorneoDao(tx);
        inscripcionDao = new JdbcInscripcionDao(tx);
        asignacionDao = new JdbcAsignacionDao(tx);
    }
}
