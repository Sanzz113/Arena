package com.arenahub.service;

import com.arenahub.dao.AsignacionDao;
import com.arenahub.dao.InscripcionDao;
import com.arenahub.dao.JugadorDao;
import com.arenahub.dao.MaterialDao;
import com.arenahub.dao.SalaDao;
import com.arenahub.dao.TorneoDao;
import com.arenahub.dao.TransactionManager;
import com.arenahub.dto.AsignacionDto;
import com.arenahub.dto.JugadorDto;
import com.arenahub.dto.TorneoDetalleDto;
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

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Lógica de negocio de torneos, inscripciones y material.
 * Las operaciones compuestas se ejecutan en una transacción: si cualquier paso falla se hace rollback.
 */
public class TorneoService {

    private static final int DURACION_POR_DEFECTO = 120;

    private final TransactionManager tx;
    private final TorneoDao torneoDao;
    private final SalaDao salaDao;
    private final JugadorDao jugadorDao;
    private final InscripcionDao inscripcionDao;
    private final MaterialDao materialDao;
    private final AsignacionDao asignacionDao;
    private final Clock clock;

    public TorneoService(TransactionManager tx, TorneoDao torneoDao, SalaDao salaDao, JugadorDao jugadorDao,
                         InscripcionDao inscripcionDao, MaterialDao materialDao, AsignacionDao asignacionDao,
                         Clock clock) {
        this.tx = tx;
        this.torneoDao = torneoDao;
        this.salaDao = salaDao;
        this.jugadorDao = jugadorDao;
        this.inscripcionDao = inscripcionDao;
        this.materialDao = materialDao;
        this.asignacionDao = asignacionDao;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ consultas

    public List<TorneoDto> listar() {
        return torneoDao.findAll().stream().map(this::toDto).toList();
    }

    public TorneoDto obtener(long id) {
        return toDto(torneoDao.findById(id).orElseThrow(() -> new NotFoundException("Torneo no encontrado")));
    }

    public TorneoDetalleDto detalle(long id) {
        Torneo torneo = torneoDao.findById(id).orElseThrow(() -> new NotFoundException("Torneo no encontrado"));
        return construirDetalle(torneo);
    }

    // ------------------------------------------------------------------ CRUD

    public TorneoDto crear(TorneoDto dto) {
        Torneo nuevo = validar(null, dto, EstadoTorneo.PROGRAMADO);
        return tx.transactional(() -> {
            verificarSalaYSolape(nuevo, null);
            return toDto(torneoDao.insert(nuevo));
        });
    }

    public TorneoDto actualizar(long id, TorneoDto dto) {
        Torneo datos = validar(id, dto, EstadoTorneo.PROGRAMADO);
        return tx.transactional(() -> {
            Torneo actual = torneoDao.findByIdForUpdate(id)
                    .orElseThrow(() -> new NotFoundException("Torneo no encontrado"));
            if (actual.estado() != EstadoTorneo.PROGRAMADO) {
                throw new ConflictException("Solo se pueden editar torneos en estado PROGRAMADO");
            }
            int inscritos = inscripcionDao.countByTorneo(id);
            if (datos.maxParticipantes() < inscritos) {
                throw new ConflictException("Ya hay " + inscritos + " jugadores inscritos: el máximo no puede ser menor");
            }
            verificarSalaYSolape(datos, id);
            torneoDao.update(datos);
            return toDto(new Torneo(id, datos.nombre(), datos.juego(), datos.fecha(), datos.duracionMin(),
                    datos.maxParticipantes(), datos.salaId(), actual.estado()));
        });
    }

    public void eliminar(long id) {
        tx.transactional(() -> {
            Torneo t = torneoDao.findByIdForUpdate(id).orElseThrow(() -> new NotFoundException("Torneo no encontrado"));
            if (t.estado() == EstadoTorneo.EN_CURSO) {
                throw new ConflictException("No se puede eliminar un torneo en curso");
            }
            torneoDao.delete(id); // inscripciones y asignaciones caen por ON DELETE CASCADE
            return null;
        });
    }

    // ------------------------------------------------------------------ estado

    public TorneoDetalleDto cambiarEstado(long id, EstadoTorneo nuevo) {
        if (nuevo == null) {
            throw new ValidationException("Estado no válido. Valores: PROGRAMADO, EN_CURSO, FINALIZADO, CANCELADO");
        }
        return tx.transactional(() -> {
            Torneo t = torneoDao.findByIdForUpdate(id).orElseThrow(() -> new NotFoundException("Torneo no encontrado"));
            if (!transicionPermitida(t.estado(), nuevo)) {
                throw new ConflictException("Transición no permitida: " + t.estado() + " → " + nuevo);
            }
            if (nuevo == EstadoTorneo.EN_CURSO && inscripcionDao.countByTorneo(id) < 2) {
                throw new ConflictException("Se necesitan al menos 2 jugadores inscritos para iniciar el torneo");
            }
            torneoDao.updateEstado(id, nuevo);
            return construirDetalle(torneoDao.findById(id).orElseThrow());
        });
    }

    static boolean transicionPermitida(EstadoTorneo desde, EstadoTorneo hasta) {
        return switch (desde) {
            case PROGRAMADO -> hasta == EstadoTorneo.EN_CURSO || hasta == EstadoTorneo.CANCELADO;
            case EN_CURSO -> hasta == EstadoTorneo.FINALIZADO || hasta == EstadoTorneo.CANCELADO;
            case FINALIZADO, CANCELADO -> false;
        };
    }

    // ------------------------------------------------------------------ inscripciones

    public TorneoDetalleDto inscribir(long torneoId, Long jugadorId) {
        long idJugador = Validations.required("jugadorId", jugadorId);
        return tx.transactional(() -> {
            Torneo t = torneoDao.findByIdForUpdate(torneoId)
                    .orElseThrow(() -> new NotFoundException("Torneo no encontrado"));
            if (t.estado() != EstadoTorneo.PROGRAMADO) {
                throw new ConflictException("Solo se puede inscribir en torneos PROGRAMADOS");
            }
            jugadorDao.findById(idJugador).orElseThrow(() -> new NotFoundException("Jugador no encontrado"));
            if (inscripcionDao.exists(torneoId, idJugador)) {
                throw new ConflictException("El jugador ya está inscrito en este torneo");
            }
            Sala sala = salaDao.findById(t.salaId()).orElseThrow(() -> new NotFoundException("Sala no encontrada"));
            int capacidad = Math.min(t.maxParticipantes(), sala.aforo());
            if (inscripcionDao.countByTorneo(torneoId) >= capacidad) {
                throw new ConflictException("Aforo completo: el torneo admite " + capacidad + " participantes");
            }
            try {
                inscripcionDao.insert(torneoId, idJugador);
            } catch (ConstraintViolationException e) {
                throw new ConflictException("El jugador ya está inscrito en este torneo");
            }
            return construirDetalle(t);
        });
    }

    public TorneoDetalleDto cancelarInscripcion(long torneoId, long jugadorId) {
        return tx.transactional(() -> {
            Torneo t = torneoDao.findByIdForUpdate(torneoId)
                    .orElseThrow(() -> new NotFoundException("Torneo no encontrado"));
            if (t.estado() != EstadoTorneo.PROGRAMADO) {
                throw new ConflictException("Solo se puede cancelar la inscripción en torneos PROGRAMADOS");
            }
            if (!inscripcionDao.delete(torneoId, jugadorId)) {
                throw new NotFoundException("El jugador no está inscrito en este torneo");
            }
            return construirDetalle(t);
        });
    }

    // ------------------------------------------------------------------ material

    /** Fija la cantidad de un material para el torneo (0 = quitarlo). Comprueba el stock disponible. */
    public TorneoDetalleDto asignarMaterial(long torneoId, Long materialId, Integer cantidad) {
        long idMaterial = Validations.required("materialId", materialId);
        int unidades = Validations.range("cantidad", cantidad, 0, 100000);
        return tx.transactional(() -> {
            Torneo t = torneoDao.findByIdForUpdate(torneoId)
                    .orElseThrow(() -> new NotFoundException("Torneo no encontrado"));
            if (t.estado() != EstadoTorneo.PROGRAMADO) {
                throw new ConflictException("Solo se puede gestionar material en torneos PROGRAMADOS");
            }
            Material m = materialDao.findByIdForUpdate(idMaterial)
                    .orElseThrow(() -> new NotFoundException("Material no encontrado"));
            int reservadoTotal = materialDao.cantidadAsignadaActiva(idMaterial);
            int yaEnEsteTorneo = asignacionDao.cantidadEnTorneo(torneoId, idMaterial);
            int disponible = m.stockTotal() - reservadoTotal + yaEnEsteTorneo;
            if (unidades > disponible) {
                throw new ConflictException("Stock insuficiente de «" + m.nombre() + "»: hay " + disponible
                        + " disponibles y se piden " + unidades);
            }
            if (unidades == 0) {
                asignacionDao.delete(torneoId, idMaterial);
            } else {
                asignacionDao.upsert(torneoId, idMaterial, unidades);
            }
            return construirDetalle(t);
        });
    }

    public TorneoDetalleDto quitarMaterial(long torneoId, long materialId) {
        return tx.transactional(() -> {
            Torneo t = torneoDao.findByIdForUpdate(torneoId)
                    .orElseThrow(() -> new NotFoundException("Torneo no encontrado"));
            if (t.estado() != EstadoTorneo.PROGRAMADO) {
                throw new ConflictException("Solo se puede gestionar material en torneos PROGRAMADOS");
            }
            if (!asignacionDao.delete(torneoId, materialId)) {
                throw new NotFoundException("El torneo no tiene ese material asignado");
            }
            return construirDetalle(t);
        });
    }

    // ------------------------------------------------------------------ helpers

    private Torneo validar(Long id, TorneoDto dto, EstadoTorneo estado) {
        if (dto == null) {
            throw new ValidationException("Cuerpo de la petición vacío");
        }
        String nombre = Validations.text("nombre", dto.nombre(), 3, 120);
        String juego = Validations.text("juego", dto.juego(), 2, 100);
        if (dto.fecha() == null) {
            throw new ValidationException("El campo 'fecha' es obligatorio");
        }
        if (!dto.fecha().isAfter(LocalDateTime.now(clock))) {
            throw new ValidationException("La fecha del torneo debe ser futura");
        }
        int duracion = dto.duracionMin() == null ? DURACION_POR_DEFECTO
                : Validations.range("duracionMin", dto.duracionMin(), 15, 1440);
        int max = Validations.range("maxParticipantes", dto.maxParticipantes(), 2, 1000);
        long salaId = Validations.required("salaId", dto.salaId());
        return new Torneo(id, nombre, juego, dto.fecha(), duracion, max, salaId, estado);
    }

    /** Comprueba que la sala existe, que cabe el torneo y que no se solapa con otra reserva. */
    private void verificarSalaYSolape(Torneo candidato, Long excluirId) {
        Sala sala = salaDao.findById(candidato.salaId())
                .orElseThrow(() -> new ValidationException("La sala indicada no existe"));
        if (candidato.maxParticipantes() > sala.aforo()) {
            throw new ConflictException("La sala «" + sala.nombre() + "» tiene un aforo de " + sala.aforo()
                    + " y el torneo pide " + candidato.maxParticipantes() + " plazas");
        }
        for (Torneo otro : torneoDao.findBySala(sala.id())) {
            if (otro.estado() == EstadoTorneo.CANCELADO || Objects.equals(otro.id(), excluirId)) {
                continue;
            }
            boolean solapa = candidato.fecha().isBefore(otro.fin()) && otro.fecha().isBefore(candidato.fin());
            if (solapa) {
                throw new ConflictException("La sala «" + sala.nombre() + "» ya está reservada por «"
                        + otro.nombre() + "» en ese horario");
            }
        }
    }

    private TorneoDto toDto(Torneo t) {
        String salaNombre = salaDao.findById(t.salaId()).map(Sala::nombre).orElse("(sin sala)");
        int inscritos = inscripcionDao.countByTorneo(t.id());
        int plazas = Math.max(0, t.maxParticipantes() - inscritos);
        return new TorneoDto(t.id(), t.nombre(), t.juego(), t.fecha(), t.duracionMin(), t.maxParticipantes(),
                t.salaId(), salaNombre, t.estado(), inscritos, plazas);
    }

    private TorneoDetalleDto construirDetalle(Torneo t) {
        List<JugadorDto> jugadores = inscripcionDao.findJugadoresByTorneo(t.id()).stream()
                .map((Jugador j) -> new JugadorDto(j.id(), j.nick(), j.email()))
                .toList();
        List<AsignacionDto> material = asignacionDao.findByTorneo(t.id()).stream()
                .map(a -> new AsignacionDto(a.materialId(),
                        materialDao.findById(a.materialId()).map(Material::nombre).orElse("?"),
                        a.cantidad()))
                .toList();
        return new TorneoDetalleDto(toDto(t), jugadores, material);
    }
}
