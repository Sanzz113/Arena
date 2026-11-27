package com.arenahub.service;

import com.arenahub.config.ServiceRegistry;
import com.arenahub.dao.TestDb;
import com.arenahub.dto.JugadorDto;
import com.arenahub.dto.MaterialDto;
import com.arenahub.dto.SalaDto;
import com.arenahub.dto.TorneoDetalleDto;
import com.arenahub.dto.TorneoDto;
import com.arenahub.exception.ConflictException;
import com.arenahub.model.EstadoTorneo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Prueba de integración: servicios reales + DAO JDBC reales + H2 en memoria.
 * Verifica las reglas de negocio y que los rollbacks dejan la BD intacta.
 */
class TorneoServiceIntegrationTest {

    private SalaService salas;
    private JugadorService jugadores;
    private MaterialService materiales;
    private TorneoService torneos;

    private final LocalDateTime base = LocalDateTime.now().plusDays(30).withHour(16).withMinute(0).withSecond(0).withNano(0);

    @BeforeEach
    void setUp() {
        ServiceRegistry registry = new ServiceRegistry(TestDb.create());
        salas = registry.salaService();
        jugadores = registry.jugadorService();
        materiales = registry.materialService();
        torneos = registry.torneoService();
    }

    private long nuevaSala(int aforo) {
        return salas.crear(new SalaDto(null, "Sala " + aforo, aforo)).id();
    }

    private long nuevoJugador(String nick) {
        return jugadores.crear(new JugadorDto(null, nick, nick + "@mail.com")).id();
    }

    private TorneoDto nuevoTorneo(String nombre, long salaId, int max, LocalDateTime fecha) {
        return torneos.crear(new TorneoDto(null, nombre, "Catan", fecha, 120, max, salaId, null, null, null, null));
    }

    @Test
    void aforoMaximoImpideLaTerceraInscripcion() {
        long sala = nuevaSala(10);
        long t = nuevoTorneo("Mini", sala, 2, base).id();
        long a = nuevoJugador("ana");
        long b = nuevoJugador("beto");
        long c = nuevoJugador("carla");

        torneos.inscribir(t, a);
        torneos.inscribir(t, b);
        assertThrows(ConflictException.class, () -> torneos.inscribir(t, c));

        TorneoDetalleDto detalle = torneos.detalle(t);
        assertEquals(2, detalle.jugadores().size());
        assertEquals(0, detalle.torneo().plazasLibres());
    }

    @Test
    void noSePuedeInscribirDosVecesAlMismoJugador() {
        long t = nuevoTorneo("Dup", nuevaSala(10), 4, base).id();
        long a = nuevoJugador("ana");

        torneos.inscribir(t, a);

        assertThrows(ConflictException.class, () -> torneos.inscribir(t, a));
        assertEquals(1, torneos.detalle(t).jugadores().size());
    }

    @Test
    void elStockSeLiberaAlCancelarUnTorneo() {
        long sala = nuevaSala(10);
        long material = materiales.crear(new MaterialDto(null, "Mandos", 5, null)).id();
        long t1 = nuevoTorneo("Uno", sala, 4, base).id();
        long t2 = nuevoTorneo("Dos", sala, 4, base.plusDays(1)).id();

        torneos.asignarMaterial(t1, material, 3);
        assertEquals(2, materiales.obtener(material).stockDisponible());

        assertThrows(ConflictException.class, () -> torneos.asignarMaterial(t2, material, 3));
        assertEquals(0, torneos.detalle(t2).material().size(), "La reserva fallida no debe dejar rastro");

        torneos.cambiarEstado(t1, EstadoTorneo.CANCELADO);
        assertEquals(5, materiales.obtener(material).stockDisponible());

        torneos.asignarMaterial(t2, material, 3);
        assertEquals(3, torneos.detalle(t2).material().get(0).cantidad());
    }

    @Test
    void modificarLaCantidadReservadaTieneEnCuentaLoYaAsignado() {
        long t = nuevoTorneo("Reasignar", nuevaSala(10), 4, base).id();
        long material = materiales.crear(new MaterialDto(null, "Mazos", 5, null)).id();

        torneos.asignarMaterial(t, material, 5);
        torneos.asignarMaterial(t, material, 4); // baja de 5 a 4: debe permitirse

        assertEquals(4, torneos.detalle(t).material().get(0).cantidad());
        assertEquals(1, materiales.obtener(material).stockDisponible());
    }

    @Test
    void dosTorneosNoPuedenSolaparseEnLaMismaSala() {
        long sala = nuevaSala(10);
        nuevoTorneo("Primero", sala, 4, base);

        assertThrows(ConflictException.class, () -> nuevoTorneo("Segundo", sala, 4, base.plusMinutes(90)));
        nuevoTorneo("Tercero", sala, 4, base.plusMinutes(120)); // justo cuando acaba el primero
    }

    @Test
    void noSeEliminaUnaSalaConTorneosNiUnMaterialAsignado() {
        long sala = nuevaSala(10);
        long t = nuevoTorneo("Ocupa", sala, 4, base).id();
        long material = materiales.crear(new MaterialDto(null, "Dados", 5, null)).id();
        torneos.asignarMaterial(t, material, 1);

        assertThrows(ConflictException.class, () -> salas.eliminar(sala));
        assertThrows(ConflictException.class, () -> materiales.eliminar(material));

        torneos.eliminar(t); // cascada: inscripciones y asignaciones
        materiales.eliminar(material);
        salas.eliminar(sala);
    }

    @Test
    void cicloDeVidaCompleto() {
        long t = nuevoTorneo("Ciclo", nuevaSala(10), 4, base).id();
        long a = nuevoJugador("ana");
        long b = nuevoJugador("beto");

        assertThrows(ConflictException.class, () -> torneos.cambiarEstado(t, EstadoTorneo.EN_CURSO));
        torneos.inscribir(t, a);
        torneos.inscribir(t, b);
        torneos.cambiarEstado(t, EstadoTorneo.EN_CURSO);
        assertThrows(ConflictException.class, () -> torneos.inscribir(t, nuevoJugador("tarde")));
        torneos.cambiarEstado(t, EstadoTorneo.FINALIZADO);

        assertEquals(EstadoTorneo.FINALIZADO, torneos.obtener(t).estado());
        assertThrows(ConflictException.class, () -> torneos.cambiarEstado(t, EstadoTorneo.PROGRAMADO));
    }
}
