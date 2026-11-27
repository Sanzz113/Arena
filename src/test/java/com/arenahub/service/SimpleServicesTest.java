package com.arenahub.service;

import com.arenahub.dao.JugadorDao;
import com.arenahub.dao.MaterialDao;
import com.arenahub.dao.SalaDao;
import com.arenahub.dao.TorneoDao;
import com.arenahub.dto.JugadorDto;
import com.arenahub.dto.MaterialDto;
import com.arenahub.dto.SalaDto;
import com.arenahub.exception.ConflictException;
import com.arenahub.exception.ConstraintViolationException;
import com.arenahub.exception.ConstraintViolationException.Kind;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SimpleServicesTest {

    private static ConstraintViolationException violation(Kind kind) {
        return new ConstraintViolationException(kind, "restricción", null);
    }

    @Nested
    class Jugadores {

        @Mock JugadorDao dao;
        JugadorService service;

        @BeforeEach
        void setUp() {
            service = new JugadorService(dao);
        }

        @Test
        void creaNormalizandoElEmail() {
            when(dao.insert(any())).thenAnswer(inv -> {
                Jugador j = inv.getArgument(0);
                return new Jugador(1L, j.nick(), j.email());
            });

            JugadorDto creado = service.crear(new JugadorDto(null, "  Neo_01 ", "NEO@Matrix.IO"));

            assertEquals(1L, creado.id());
            assertEquals("Neo_01", creado.nick());
            assertEquals("neo@matrix.io", creado.email());
        }

        @Test
        void rechazaDatosInvalidos() {
            assertThrows(ValidationException.class, () -> service.crear(new JugadorDto(null, "ab", "a@b.com")));
            assertThrows(ValidationException.class, () -> service.crear(new JugadorDto(null, "con espacios", "a@b.com")));
            assertThrows(ValidationException.class, () -> service.crear(new JugadorDto(null, "valido", "no-es-email")));
            assertThrows(ValidationException.class, () -> service.crear(new JugadorDto(null, "valido", null)));
            assertThrows(ValidationException.class, () -> service.crear(null));
            verify(dao, never()).insert(any());
        }

        @Test
        void duplicadoSeTraduceAConflicto() {
            when(dao.insert(any())).thenThrow(violation(Kind.DUPLICATE));

            assertThrows(ConflictException.class, () -> service.crear(new JugadorDto(null, "neo", "neo@mail.com")));
        }

        @Test
        void obtenerInexistente() {
            assertThrows(NotFoundException.class, () -> service.obtener(9));
        }

        @Test
        void actualizarInexistente() {
            when(dao.update(any())).thenReturn(false);
            assertThrows(NotFoundException.class,
                    () -> service.actualizar(9, new JugadorDto(null, "neo", "neo@mail.com")));
        }

        @Test
        void eliminarInexistente() {
            when(dao.delete(9)).thenReturn(false);
            assertThrows(NotFoundException.class, () -> service.eliminar(9));
        }
    }

    @Nested
    class Salas {

        @Mock SalaDao salaDao;
        @Mock TorneoDao torneoDao;
        SalaService service;

        @BeforeEach
        void setUp() {
            service = new SalaService(Fakes.passthroughTx(), salaDao, torneoDao);
        }

        @Test
        void validaAforoPositivo() {
            assertThrows(ValidationException.class, () -> service.crear(new SalaDto(null, "Sala", 0)));
            assertThrows(ValidationException.class, () -> service.crear(new SalaDto(null, "Sala", null)));
            assertThrows(ValidationException.class, () -> service.crear(new SalaDto(null, "", 5)));
        }

        @Test
        void nombreDuplicadoEsConflicto() {
            when(salaDao.insert(any())).thenThrow(violation(Kind.DUPLICATE));
            assertThrows(ConflictException.class, () -> service.crear(new SalaDto(null, "Sala", 5)));
        }

        @Test
        void noSeReduceElAforoPorDebajoDeUnTorneoActivo() {
            when(salaDao.findById(1L)).thenReturn(Optional.of(new Sala(1L, "Sala", 20)));
            when(torneoDao.findBySala(1L)).thenReturn(List.of(new Torneo(5L, "Copa", "Smash",
                    LocalDateTime.of(2030, 1, 1, 10, 0), 60, 12, 1L, EstadoTorneo.PROGRAMADO)));

            assertThrows(ConflictException.class, () -> service.actualizar(1L, new SalaDto(null, "Sala", 10)));
            verify(salaDao, never()).update(any());
        }

        @Test
        void siElTorneoEstaFinalizadoSePuedeReducir() {
            when(salaDao.findById(1L)).thenReturn(Optional.of(new Sala(1L, "Sala", 20)));
            when(torneoDao.findBySala(1L)).thenReturn(List.of(new Torneo(5L, "Copa", "Smash",
                    LocalDateTime.of(2020, 1, 1, 10, 0), 60, 12, 1L, EstadoTorneo.FINALIZADO)));

            SalaDto actualizada = service.actualizar(1L, new SalaDto(null, "Sala", 10));

            assertEquals(10, actualizada.aforo());
        }

        @Test
        void eliminarSalaConTorneosEsConflicto() {
            when(salaDao.delete(1L)).thenThrow(violation(Kind.FOREIGN_KEY));
            assertThrows(ConflictException.class, () -> service.eliminar(1L));
        }

        @Test
        void eliminarSalaInexistente() {
            when(salaDao.delete(1L)).thenReturn(false);
            assertThrows(NotFoundException.class, () -> service.eliminar(1L));
        }
    }

    @Nested
    class Materiales {

        @Mock MaterialDao dao;
        MaterialService service;

        @BeforeEach
        void setUp() {
            service = new MaterialService(Fakes.passthroughTx(), dao);
        }

        @Test
        void listaCalculaStockDisponible() {
            when(dao.findAll()).thenReturn(List.of(new Material(1L, "Mandos", 10)));
            when(dao.cantidadAsignadaActiva(1L)).thenReturn(4);

            MaterialDto dto = service.listar().get(0);

            assertEquals(10, dto.stockTotal());
            assertEquals(6, dto.stockDisponible());
        }

        @Test
        void noSePuedeReducirElStockPorDebajoDeLoReservado() {
            when(dao.findByIdForUpdate(1L)).thenReturn(Optional.of(new Material(1L, "Mandos", 10)));
            when(dao.cantidadAsignadaActiva(1L)).thenReturn(7);

            assertThrows(ConflictException.class, () -> service.actualizar(1L, new MaterialDto(null, "Mandos", 5, null)));
            verify(dao, never()).update(any());
        }

        @Test
        void stockNegativoEsInvalido() {
            assertThrows(ValidationException.class, () -> service.crear(new MaterialDto(null, "Dados", -1, null)));
        }

        @Test
        void eliminarMaterialAsignadoEsConflicto() {
            when(dao.delete(1L)).thenThrow(violation(Kind.FOREIGN_KEY));
            assertThrows(ConflictException.class, () -> service.eliminar(1L));
        }
    }
}
