package com.arenahub.dao;

import com.arenahub.exception.ConstraintViolationException;
import com.arenahub.exception.ConstraintViolationException.Kind;
import com.arenahub.model.AsignacionMaterial;
import com.arenahub.model.EstadoTorneo;
import com.arenahub.model.Jugador;
import com.arenahub.model.Material;
import com.arenahub.model.Sala;
import com.arenahub.model.Torneo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TorneoDaoTest extends AbstractDaoTest {

    private Sala sala;
    private Torneo torneo;

    @BeforeEach
    void datosBase() {
        sala = salaDao.insert(new Sala(null, "Sala Base", 10));
        torneo = torneoDao.insert(new Torneo(null, "Liga", "Catan", LocalDateTime.of(2030, 3, 10, 17, 30),
                180, 6, sala.id(), EstadoTorneo.PROGRAMADO));
    }

    @Test
    void insertaYRecuperaTodosLosCampos() {
        assertNotNull(torneo.id());
        Torneo leido = torneoDao.findById(torneo.id()).orElseThrow();

        assertEquals("Liga", leido.nombre());
        assertEquals(LocalDateTime.of(2030, 3, 10, 17, 30), leido.fecha());
        assertEquals(180, leido.duracionMin());
        assertEquals(sala.id(), leido.salaId());
        assertEquals(EstadoTorneo.PROGRAMADO, leido.estado());
    }

    @Test
    void actualizaDatosYEstado() {
        Torneo cambiado = new Torneo(torneo.id(), "Liga Pro", "Carcassonne", torneo.fecha(), 90, 4,
                sala.id(), EstadoTorneo.PROGRAMADO);

        assertTrue(torneoDao.update(cambiado));
        assertTrue(torneoDao.updateEstado(torneo.id(), EstadoTorneo.EN_CURSO));

        Torneo leido = torneoDao.findById(torneo.id()).orElseThrow();
        assertEquals("Liga Pro", leido.nombre());
        assertEquals(EstadoTorneo.EN_CURSO, leido.estado());
    }

    @Test
    void torneoInexistente() {
        assertTrue(torneoDao.findById(404).isEmpty());
        assertTrue(torneoDao.findByIdForUpdate(404).isEmpty());
        assertFalse(torneoDao.delete(404));
        assertFalse(torneoDao.updateEstado(404, EstadoTorneo.CANCELADO));
    }

    @Test
    void torneoConSalaInexistenteViolaClaveForanea() {
        ConstraintViolationException ex = assertThrows(ConstraintViolationException.class,
                () -> torneoDao.insert(new Torneo(null, "X", "Y", torneo.fecha(), 60, 4, 999L,
                        EstadoTorneo.PROGRAMADO)));
        assertEquals(Kind.FOREIGN_KEY, ex.getKind());
    }

    @Test
    void estadoInvalidoViolaCheckDeLaBd() {
        // Solo posible saltándose el enum: comprueba que la BD protege la integridad por sí misma
        assertThrows(ConstraintViolationException.class, () -> {
            try (var conn = ds.getConnection(); var ps = conn.prepareStatement(
                    "UPDATE torneos SET estado = 'INVENTADO' WHERE id = ?")) {
                ps.setLong(1, torneo.id());
                ps.executeUpdate();
            } catch (java.sql.SQLException e) {
                throw BaseJdbcDao.translate("update", e);
            }
        });
    }

    @Test
    void findBySalaSoloDevuelveLosDeEsaSala() {
        Sala otra = salaDao.insert(new Sala(null, "Otra", 5));
        torneoDao.insert(new Torneo(null, "Otro", "Ajedrez", torneo.fecha().plusDays(1), 60, 2, otra.id(),
                EstadoTorneo.PROGRAMADO));

        List<Torneo> deSala = torneoDao.findBySala(sala.id());

        assertEquals(1, deSala.size());
        assertEquals("Liga", deSala.get(0).nombre());
    }

    // ---------------------------------------------------------------- inscripciones (N:M)

    @Test
    void inscribeCuentaYListaJugadores() {
        Jugador a = jugadorDao.insert(new Jugador(null, "ana", "ana@mail.com"));
        Jugador b = jugadorDao.insert(new Jugador(null, "beto", "beto@mail.com"));

        inscripcionDao.insert(torneo.id(), a.id());
        inscripcionDao.insert(torneo.id(), b.id());

        assertEquals(2, inscripcionDao.countByTorneo(torneo.id()));
        assertTrue(inscripcionDao.exists(torneo.id(), a.id()));
        assertEquals(2, inscripcionDao.findJugadoresByTorneo(torneo.id()).size());
    }

    @Test
    void inscripcionDuplicadaViolaClavePrimaria() {
        Jugador a = jugadorDao.insert(new Jugador(null, "ana", "ana@mail.com"));
        inscripcionDao.insert(torneo.id(), a.id());

        ConstraintViolationException ex = assertThrows(ConstraintViolationException.class,
                () -> inscripcionDao.insert(torneo.id(), a.id()));
        assertEquals(Kind.DUPLICATE, ex.getKind());
    }

    @Test
    void inscribirJugadorInexistenteViolaClaveForanea() {
        assertThrows(ConstraintViolationException.class, () -> inscripcionDao.insert(torneo.id(), 999L));
    }

    @Test
    void desinscribirDevuelveFalseSiNoExiste() {
        assertFalse(inscripcionDao.delete(torneo.id(), 12345L));
    }

    @Test
    void borrarTorneoEliminaEnCascadaInscripcionesYAsignaciones() {
        Jugador a = jugadorDao.insert(new Jugador(null, "ana", "ana@mail.com"));
        Material m = materialDao.insert(new Material(null, "Tablero", 5));
        inscripcionDao.insert(torneo.id(), a.id());
        asignacionDao.upsert(torneo.id(), m.id(), 2);

        assertTrue(torneoDao.delete(torneo.id()));

        assertEquals(0, inscripcionDao.countByTorneo(torneo.id()));
        assertTrue(asignacionDao.findByTorneo(torneo.id()).isEmpty());
        assertTrue(jugadorDao.findById(a.id()).isPresent(), "El jugador no debe borrarse");
    }

    @Test
    void borrarJugadorEliminaSusInscripciones() {
        Jugador a = jugadorDao.insert(new Jugador(null, "ana", "ana@mail.com"));
        inscripcionDao.insert(torneo.id(), a.id());

        jugadorDao.delete(a.id());

        assertEquals(0, inscripcionDao.countByTorneo(torneo.id()));
    }

    // ---------------------------------------------------------------- asignaciones de material

    @Test
    void upsertCreaYLuegoActualiza() {
        Material m = materialDao.insert(new Material(null, "Mazo", 10));

        asignacionDao.upsert(torneo.id(), m.id(), 3);
        assertEquals(3, asignacionDao.cantidadEnTorneo(torneo.id(), m.id()));

        asignacionDao.upsert(torneo.id(), m.id(), 7);
        assertEquals(7, asignacionDao.cantidadEnTorneo(torneo.id(), m.id()));
        assertEquals(List.of(new AsignacionMaterial(torneo.id(), m.id(), 7)),
                asignacionDao.findByTorneo(torneo.id()));
    }

    @Test
    void cantidadCeroViolaCheck() {
        Material m = materialDao.insert(new Material(null, "Mazo", 10));
        assertThrows(ConstraintViolationException.class, () -> asignacionDao.upsert(torneo.id(), m.id(), 0));
    }

    @Test
    void quitarAsignacion() {
        Material m = materialDao.insert(new Material(null, "Mazo", 10));
        asignacionDao.upsert(torneo.id(), m.id(), 3);

        assertTrue(asignacionDao.delete(torneo.id(), m.id()));
        assertFalse(asignacionDao.delete(torneo.id(), m.id()));
        assertEquals(0, asignacionDao.cantidadEnTorneo(torneo.id(), m.id()));
    }
}
