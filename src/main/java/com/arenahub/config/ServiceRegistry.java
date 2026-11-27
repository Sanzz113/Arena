package com.arenahub.config;

import com.arenahub.dao.JdbcAsignacionDao;
import com.arenahub.dao.JdbcInscripcionDao;
import com.arenahub.dao.JdbcJugadorDao;
import com.arenahub.dao.JdbcMaterialDao;
import com.arenahub.dao.JdbcSalaDao;
import com.arenahub.dao.JdbcTorneoDao;
import com.arenahub.dao.TransactionManager;
import com.arenahub.service.JugadorService;
import com.arenahub.service.MaterialService;
import com.arenahub.service.SalaService;
import com.arenahub.service.TorneoService;

import javax.sql.DataSource;
import java.time.Clock;

/** Composición manual de dependencias (DAO → Servicio) a partir de un DataSource. */
public class ServiceRegistry {

    public static final String ATTRIBUTE = "arenahub.services";

    private final SalaService salaService;
    private final JugadorService jugadorService;
    private final MaterialService materialService;
    private final TorneoService torneoService;

    public ServiceRegistry(DataSource dataSource) {
        TransactionManager tx = new TransactionManager(dataSource);

        JdbcSalaDao salaDao = new JdbcSalaDao(tx);
        JdbcJugadorDao jugadorDao = new JdbcJugadorDao(tx);
        JdbcMaterialDao materialDao = new JdbcMaterialDao(tx);
        JdbcTorneoDao torneoDao = new JdbcTorneoDao(tx);
        JdbcInscripcionDao inscripcionDao = new JdbcInscripcionDao(tx);
        JdbcAsignacionDao asignacionDao = new JdbcAsignacionDao(tx);

        this.salaService = new SalaService(tx, salaDao, torneoDao);
        this.jugadorService = new JugadorService(jugadorDao);
        this.materialService = new MaterialService(tx, materialDao);
        this.torneoService = new TorneoService(tx, torneoDao, salaDao, jugadorDao, inscripcionDao,
                materialDao, asignacionDao, Clock.systemDefaultZone());
    }

    public SalaService salaService() {
        return salaService;
    }

    public JugadorService jugadorService() {
        return jugadorService;
    }

    public MaterialService materialService() {
        return materialService;
    }

    public TorneoService torneoService() {
        return torneoService;
    }
}
