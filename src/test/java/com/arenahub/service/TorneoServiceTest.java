package com.arenahub.service;

import com.arenahub.dao.AsignacionDao;
import com.arenahub.dao.InscripcionDao;
import com.arenahub.dao.JugadorDao;
import com.arenahub.dao.MaterialDao;
import com.arenahub.dao.SalaDao;
import com.arenahub.dao.TorneoDao;
import com.arenahub.dto.TorneoDto;
import com.arenahub.exception.ConflictException;
import com.arenahub.exception.ConstraintViolationException;
import com.arenahub.exception.NotFoundException;
import com.arenahub.exception.ValidationException;
import com.arenahub.model.EstadoTorneo;
import com.arenahub.model.Jugador;
import com.arenahub.model.Material;
import com.arenahub.model.Sala;
import com.arenahub.model.Torneo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TorneoServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime FUTURO = LocalDateTime.of(2026, 12, 5, 17, 0);

    @Mock TorneoDao torneoDao;
    @Mock SalaDao salaDao;
    @Mock JugadorDao jugadorDao;
    @Mock InscripcionDao inscripcionDao;
    @Mock MaterialDao materialDao;
    @Mock AsignacionDao asignacionDao;

    TorneoService service;

    final Sala sala = new Sala(10L, "Sala Tablero", 10);

    @BeforeEach
    void setUp() {
        service = new TorneoService(Fakes.passthroughTx(), torneoDao, salaDao, jugadorDao, inscripcionDao,
                materialDao, asignacionDao, CLOCK);
        when(salaDao.findById(10L)).thenReturn(Optional.of(sala));
    }

    private Torneo torneo(EstadoTorneo estado, int max) {
        return new Torneo(1L, "Liga", "Catan", FUTURO, 120, max, 10L, estado);
    }

    private void torneoExiste(Torneo t) {
        when(torneoDao.findByIdForUpdate(t.id())).thenReturn(Optional.of(t));
        when(torneoDao.findById(t.id())).thenReturn(Optional.of(t));
    }

    @Nested
    class Inscribir {

        @BeforeEach
        void jugador() {
            when(jugadorDao.findById(5L)).thenReturn(Optional.of(new Jugador(5L, "neo", "neo@mail.com")));
        }

        @Test
        void caminoFeliz() {
            torneoExiste(torneo(EstadoTorneo.PROGRAMADO, 2));
            when(inscripcionDao.countByTorneo(1L)).thenReturn(1);

            service.inscribir(1L, 5L);

            verify(inscripcionDao).insert(1L, 5L);
        }

        @Test
        void aforoCompletoRechazaYNoInserta() {
            torneoExiste(torneo(EstadoTorneo.PROGRAMADO, 2));
            when(inscripcionDao.countByTorneo(1L)).thenReturn(2);

            assertThrows(ConflictException.class, () -> service.inscribir(1L, 5L));

            verify(inscripcionDao, never()).insert(anyLong(), anyLong());
        }

        @Test
        void elAforoDeLaSalaTambienLimita() {
            when(salaDao.findById(10L)).thenReturn(Optional.of(new Sala(10L, "Pequeña", 3)));
            torneoExiste(torneo(EstadoTorneo.PROGRAMADO, 8));
            when(inscripcionDao.countByTorneo(1L)).thenReturn(3);

            assertThrows(ConflictException.class, () -> service.inscribir(1L, 5L));
        }

        @Test
        void jugadorDuplicadoEsConflicto() {
            torneoExiste(torneo(EstadoTorneo.PROGRAMADO, 4));
            when(inscripcionDao.exists(1L, 5L)).thenReturn(true);

            assertThrows(ConflictException.class, () -> service.inscribir(1L, 5L));
            verify(inscripcionDao, never()).insert(anyLong(), anyLong());
        }

        @Test
        void carreraConcurrenteDetectadaPorLaClavePrimaria() {
            torneoExiste(torneo(EstadoTorneo.PROGRAMADO, 4));
            org.mockito.Mockito.doThrow(new ConstraintViolationException(
                    ConstraintViolationException.Kind.DUPLICATE, "dup", null)).when(inscripcionDao).insert(1L, 5L);

            assertThrows(ConflictException.class, () -> service.inscribir(1L, 5L));
        }

        @Test
        void torneoInexistente() {
            assertThrows(NotFoundException.class, () -> service.inscribir(99L, 5L));
        }

        @Test
        void jugadorInexistente() {
            torneoExiste(torneo(EstadoTorneo.PROGRAMADO, 4));
            assertThrows(NotFoundException.class, () -> service.inscribir(1L, 77L));
        }

        @Test
        void soloSeInscribeEnTorneosProgramados() {
            torneoExiste(torneo(EstadoTorneo.EN_CURSO, 4));
            assertThrows(ConflictException.class, () -> service.inscribir(1L, 5L));
        }

        @Test
        void jugadorIdObligatorio() {
            assertThrows(ValidationException.class, () -> service.inscribir(1L, null));
        }

        @Test
        void cancelarInscripcionInexistenteEsNotFound() {
            torneoExiste(torneo(EstadoTorneo.PROGRAMADO, 4));
            when(inscripcionDao.delete(1L, 5L)).thenReturn(false);

            assertThrows(NotFoundException.class, () -> service.cancelarInscripcion(1L, 5L));
        }

        @Test
        void cancelarInscripcionCorrecta() {
            torneoExiste(torneo(EstadoTorneo.PROGRAMADO, 4));
            when(inscripcionDao.delete(1L, 5L)).thenReturn(true);

            service.cancelarInscripcion(1L, 5L);

            verify(inscripcionDao).delete(1L, 5L);
        }
    }

    @Nested
    class Material_ {

        @BeforeEach
        void preparar() {
            torneoExiste(torneo(EstadoTorneo.PROGRAMADO, 8));
            // stock 10, 8 reservados en total (3 son de este torneo) -> disponibles para este torneo: 5
            when(materialDao.findByIdForUpdate(7L)).thenReturn(Optional.of(new Material(7L, "Mandos", 10)));
            when(materialDao.cantidadAsignadaActiva(7L)).thenReturn(8);
            when(asignacionDao.cantidadEnTorneo(1L, 7L)).thenReturn(3);
        }

        @Test
        void asignaSiHayStock() {
            service.asignarMaterial(1L, 7L, 5);
            verify(asignacionDao).upsert(1L, 7L, 5);
        }

        @Test
        void rechazaSiSuperaElStockDisponible() {
            ConflictException ex = assertThrows(ConflictException.class, () -> service.asignarMaterial(1L, 7L, 6));
            assertEquals(true, ex.getMessage().contains("Stock insuficiente"));
            verify(asignacionDao, never()).upsert(anyLong(), anyLong(), anyInt());
        }

        @Test
        void cantidadCeroQuitaElMaterial() {
            service.asignarMaterial(1L, 7L, 0);
            verify(asignacionDao).delete(1L, 7L);
        }

        @Test
        void cantidadNegativaEsInvalida() {
            assertThrows(ValidationException.class, () -> service.asignarMaterial(1L, 7L, -2));
        }

        @Test
        void materialInexistente() {
            assertThrows(NotFoundException.class, () -> service.asignarMaterial(1L, 999L, 1));
        }

        @Test
        void quitarMaterialNoAsignadoEsNotFound() {
            when(asignacionDao.delete(1L, 7L)).thenReturn(false);
            assertThrows(NotFoundException.class, () -> service.quitarMaterial(1L, 7L));
        }

        @Test
        void noSeGestionaMaterialEnTorneosFinalizados() {
            torneoExiste(torneo(EstadoTorneo.FINALIZADO, 8));
            assertThrows(ConflictException.class, () -> service.asignarMaterial(1L, 7L, 1));
        }
    }

    @Nested
    class Crear {

        private TorneoDto dto(LocalDateTime fecha, int max, Long salaId) {
            return new TorneoDto(null, "Copa", "Smash", fecha, 120, max, salaId, null, null, null, null);
        }

        @BeforeEach
        void insertDevuelveConId() {
            when(torneoDao.insert(any())).thenAnswer(inv -> {
                Torneo t = inv.getArgument(0);
                return new Torneo(99L, t.nombre(), t.juego(), t.fecha(), t.duracionMin(), t.maxParticipantes(),
                        t.salaId(), t.estado());
            });
        }

        @Test
        void caminoFeliz() {
            TorneoDto creado = service.crear(dto(FUTURO, 8, 10L));

            assertEquals(99L, creado.id());
            assertEquals(EstadoTorneo.PROGRAMADO, creado.estado());
            assertEquals("Sala Tablero", creado.salaNombre());
        }

        @Test
        void fechaPasadaInvalida() {
            assertThrows(ValidationException.class, () -> service.crear(dto(LocalDateTime.of(2026, 1, 1, 10, 0), 8, 10L)));
        }

        @Test
        void camposObligatorios() {
            assertThrows(ValidationException.class,
                    () -> service.crear(new TorneoDto(null, " ", "Juego", FUTURO, 60, 4, 10L, null, null, null, null)));
            assertThrows(ValidationException.class, () -> service.crear(dto(null, 4, 10L)));
            assertThrows(ValidationException.class, () -> service.crear(dto(FUTURO, 1, 10L)));
            assertThrows(ValidationException.class, () -> service.crear(dto(FUTURO, 4, null)));
        }

        @Test
        void salaInexistente() {
            assertThrows(ValidationException.class, () -> service.crear(dto(FUTURO, 4, 555L)));
        }

        @Test
        void noCabenMasParticipantesQueElAforo() {
            assertThrows(ConflictException.class, () -> service.crear(dto(FUTURO, 11, 10L)));
            verify(torneoDao, never()).insert(any());
        }

        @Test
        void salaOcupadaEnEseHorario() {
            when(torneoDao.findBySala(10L)).thenReturn(List.of(torneo(EstadoTorneo.PROGRAMADO, 4))); // 17:00-19:00

            assertThrows(ConflictException.class, () -> service.crear(dto(FUTURO.plusHours(1), 4, 10L)));
        }

        @Test
        void reservaContiguaNoSolapa() {
            when(torneoDao.findBySala(10L)).thenReturn(List.of(torneo(EstadoTorneo.PROGRAMADO, 4))); // acaba 19:00

            TorneoDto creado = service.crear(dto(FUTURO.plusHours(2), 4, 10L));

            assertEquals(99L, creado.id());
        }

        @Test
        void unTorneoCanceladoNoBloqueaLaSala() {
            when(torneoDao.findBySala(10L)).thenReturn(List.of(torneo(EstadoTorneo.CANCELADO, 4)));

            service.crear(dto(FUTURO, 4, 10L));

            verify(torneoDao).insert(any());
        }
    }

    @Nested
    class Estados {

        @Test
        void iniciarRequiereAlMenosDosJugadores() {
            torneoExiste(torneo(EstadoTorneo.PROGRAMADO, 4));
            when(inscripcionDao.countByTorneo(1L)).thenReturn(1);

            assertThrows(ConflictException.class, () -> service.cambiarEstado(1L, EstadoTorneo.EN_CURSO));
            verify(torneoDao, never()).updateEstado(anyLong(), any());
        }

        @Test
        void iniciarConDosJugadores() {
            torneoExiste(torneo(EstadoTorneo.PROGRAMADO, 4));
            when(inscripcionDao.countByTorneo(1L)).thenReturn(2);

            service.cambiarEstado(1L, EstadoTorneo.EN_CURSO);

            verify(torneoDao).updateEstado(1L, EstadoTorneo.EN_CURSO);
        }

        @Test
        void transicionesPermitidasYProhibidas() {
            assertEquals(true, TorneoService.transicionPermitida(EstadoTorneo.PROGRAMADO, EstadoTorneo.CANCELADO));
            assertEquals(true, TorneoService.transicionPermitida(EstadoTorneo.EN_CURSO, EstadoTorneo.FINALIZADO));
            assertEquals(false, TorneoService.transicionPermitida(EstadoTorneo.PROGRAMADO, EstadoTorneo.FINALIZADO));
            assertEquals(false, TorneoService.transicionPermitida(EstadoTorneo.FINALIZADO, EstadoTorneo.EN_CURSO));
            assertEquals(false, TorneoService.transicionPermitida(EstadoTorneo.CANCELADO, EstadoTorneo.PROGRAMADO));
        }

        @Test
        void estadoNuloEsInvalido() {
            assertThrows(ValidationException.class, () -> service.cambiarEstado(1L, null));
        }

        @Test
        void noSePuedeEliminarUnTorneoEnCurso() {
            torneoExiste(torneo(EstadoTorneo.EN_CURSO, 4));
            assertThrows(ConflictException.class, () -> service.eliminar(1L));
            verify(torneoDao, never()).delete(anyLong());
        }

        @Test
        void eliminarTorneoInexistente() {
            assertThrows(NotFoundException.class, () -> service.eliminar(404L));
        }
    }

    @Nested
    class Actualizar {

        @Test
        void noSePuedeBajarElMaximoPorDebajoDeLosInscritos() {
            torneoExiste(torneo(EstadoTorneo.PROGRAMADO, 8));
            when(inscripcionDao.countByTorneo(1L)).thenReturn(5);

            TorneoDto dto = new TorneoDto(null, "Liga", "Catan", FUTURO, 120, 4, 10L, null, null, null, null);
            assertThrows(ConflictException.class, () -> service.actualizar(1L, dto));
            verify(torneoDao, never()).update(any());
        }

        @Test
        void soloSeEditanTorneosProgramados() {
            torneoExiste(torneo(EstadoTorneo.FINALIZADO, 8));

            TorneoDto dto = new TorneoDto(null, "Liga", "Catan", FUTURO, 120, 8, 10L, null, null, null, null);
            assertThrows(ConflictException.class, () -> service.actualizar(1L, dto));
        }

        @Test
        void editarNoChocaConsigoMismo() {
            Torneo actual = torneo(EstadoTorneo.PROGRAMADO, 8);
            torneoExiste(actual);
            when(torneoDao.findBySala(10L)).thenReturn(List.of(actual));

            TorneoDto dto = new TorneoDto(null, "Liga v2", "Catan", FUTURO, 120, 6, 10L, null, null, null, null);
            TorneoDto resultado = service.actualizar(1L, dto);

            assertEquals("Liga v2", resultado.nombre());
            verify(torneoDao).update(any());
        }
    }
}
