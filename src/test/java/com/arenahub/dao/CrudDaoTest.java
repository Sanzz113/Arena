package com.arenahub.dao;

import com.arenahub.exception.ConstraintViolationException;
import com.arenahub.exception.ConstraintViolationException.Kind;
import com.arenahub.model.EstadoTorneo;
import com.arenahub.model.Jugador;
import com.arenahub.model.Material;
import com.arenahub.model.Sala;
import com.arenahub.model.Torneo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrudDaoTest extends AbstractDaoTest {

    @Nested
    @DisplayName("SalaDao")
    class Salas {

        @Test
        void insertaYRecuperaConIdGenerado() {
            Sala creada = salaDao.insert(new Sala(null, "Sala Norte", 10));

            assertNotNull(creada.id());
            Sala leida = salaDao.findById(creada.id()).orElseThrow();
            assertEquals("Sala Norte", leida.nombre());
            assertEquals(10, leida.aforo());
        }

        @Test
        void actualizaYBorra() {
            Sala s = salaDao.insert(new Sala(null, "Vieja", 5));

            assertTrue(salaDao.update(new Sala(s.id(), "Nueva", 8)));
            assertEquals("Nueva", salaDao.findById(s.id()).orElseThrow().nombre());

            assertTrue(salaDao.delete(s.id()));
            assertTrue(salaDao.findById(s.id()).isEmpty());
        }

        @Test
        void registroInexistenteDevuelveVacioYFalse() {
            assertTrue(salaDao.findById(999).isEmpty());
            assertFalse(salaDao.update(new Sala(999L, "X", 1)));
            assertFalse(salaDao.delete(999));
        }

        @Test
        void nombreDuplicadoLanzaConstraintDuplicate() {
            salaDao.insert(new Sala(null, "Repetida", 5));

            ConstraintViolationException ex = assertThrows(ConstraintViolationException.class,
                    () -> salaDao.insert(new Sala(null, "Repetida", 6)));
            assertEquals(Kind.DUPLICATE, ex.getKind());
        }

        @Test
        void aforoNoPositivoViolaCheck() {
            assertThrows(ConstraintViolationException.class, () -> salaDao.insert(new Sala(null, "Cero", 0)));
        }

        @Test
        void noSePuedeBorrarSalaConTorneos() {
            Sala s = salaDao.insert(new Sala(null, "Con torneo", 10));
            torneoDao.insert(torneo(s.id(), "T1"));

            ConstraintViolationException ex = assertThrows(ConstraintViolationException.class,
                    () -> salaDao.delete(s.id()));
            assertEquals(Kind.FOREIGN_KEY, ex.getKind());
        }

        @Test
        void listaOrdenadaPorNombre() {
            salaDao.insert(new Sala(null, "B", 1));
            salaDao.insert(new Sala(null, "A", 1));

            var lista = salaDao.findAll();
            assertEquals(2, lista.size());
            assertEquals("A", lista.get(0).nombre());
        }
    }

    @Nested
    @DisplayName("JugadorDao")
    class Jugadores {

        @Test
        void crudCompleto() {
            Jugador j = jugadorDao.insert(new Jugador(null, "neo", "neo@matrix.io"));
            assertNotNull(j.id());

            assertTrue(jugadorDao.update(new Jugador(j.id(), "neo2", "neo@matrix.io")));
            assertEquals("neo2", jugadorDao.findById(j.id()).orElseThrow().nick());

            assertTrue(jugadorDao.delete(j.id()));
            assertTrue(jugadorDao.findAll().isEmpty());
        }

        @Test
        void emailDuplicadoLanzaConstraintDuplicate() {
            jugadorDao.insert(new Jugador(null, "uno", "mismo@mail.com"));

            ConstraintViolationException ex = assertThrows(ConstraintViolationException.class,
                    () -> jugadorDao.insert(new Jugador(null, "dos", "mismo@mail.com")));
            assertEquals(Kind.DUPLICATE, ex.getKind());
        }

        @Test
        void nickDuplicadoLanzaConstraintDuplicate() {
            jugadorDao.insert(new Jugador(null, "igual", "a@mail.com"));

            assertThrows(ConstraintViolationException.class,
                    () -> jugadorDao.insert(new Jugador(null, "igual", "b@mail.com")));
        }

        @Test
        void sqlInjectionNoSeEjecutaPorqueSeUsaPreparedStatement() {
            jugadorDao.insert(new Jugador(null, "victima", "v@mail.com"));
            String malicioso = "x'; DROP TABLE jugadores; --";

            jugadorDao.insert(new Jugador(null, "atacante", malicioso));

            assertEquals(2, jugadorDao.findAll().size());
            assertEquals(malicioso, jugadorDao.findAll().stream()
                    .filter(j -> j.nick().equals("atacante")).findFirst().orElseThrow().email());
        }
    }

    @Nested
    @DisplayName("MaterialDao")
    class Materiales {

        @Test
        void crudCompleto() {
            Material m = materialDao.insert(new Material(null, "Dados", 20));
            assertEquals(20, materialDao.findById(m.id()).orElseThrow().stockTotal());

            assertTrue(materialDao.update(new Material(m.id(), "Dados D20", 25)));
            assertEquals("Dados D20", materialDao.findById(m.id()).orElseThrow().nombre());

            assertTrue(materialDao.delete(m.id()));
            assertTrue(materialDao.findById(m.id()).isEmpty());
        }

        @Test
        void stockNegativoViolaCheck() {
            assertThrows(ConstraintViolationException.class,
                    () -> materialDao.insert(new Material(null, "Roto", -1)));
        }

        @Test
        void cantidadAsignadaActivaIgnoraTorneosCancelados() {
            Sala s = salaDao.insert(new Sala(null, "S", 10));
            Material m = materialDao.insert(new Material(null, "Mandos", 10));
            Torneo activo = torneoDao.insert(torneo(s.id(), "Activo"));
            Torneo cancelado = torneoDao.insert(torneo(s.id(), "Cancelado"));
            torneoDao.updateEstado(cancelado.id(), EstadoTorneo.CANCELADO);

            asignacionDao.upsert(activo.id(), m.id(), 4);
            asignacionDao.upsert(cancelado.id(), m.id(), 5);

            assertEquals(4, materialDao.cantidadAsignadaActiva(m.id()));
        }

        @Test
        void noSePuedeBorrarMaterialAsignado() {
            Sala s = salaDao.insert(new Sala(null, "S", 10));
            Material m = materialDao.insert(new Material(null, "Mandos", 10));
            Torneo t = torneoDao.insert(torneo(s.id(), "T"));
            asignacionDao.upsert(t.id(), m.id(), 2);

            assertThrows(ConstraintViolationException.class, () -> materialDao.delete(m.id()));
        }
    }

    static Torneo torneo(long salaId, String nombre) {
        return new Torneo(null, nombre, "Catan", LocalDateTime.of(2030, 1, 15, 18, 0), 120, 4, salaId,
                EstadoTorneo.PROGRAMADO);
    }
}
