package com.arenahub.service;

import com.arenahub.dao.SalaDao;
import com.arenahub.dao.TorneoDao;
import com.arenahub.dao.TransactionManager;
import com.arenahub.dto.SalaDto;
import com.arenahub.exception.ConflictException;
import com.arenahub.exception.ConstraintViolationException;
import com.arenahub.exception.NotFoundException;
import com.arenahub.model.Sala;
import com.arenahub.model.Torneo;

import java.util.List;

public class SalaService {

    private final TransactionManager tx;
    private final SalaDao salaDao;
    private final TorneoDao torneoDao;

    public SalaService(TransactionManager tx, SalaDao salaDao, TorneoDao torneoDao) {
        this.tx = tx;
        this.salaDao = salaDao;
        this.torneoDao = torneoDao;
    }

    public List<SalaDto> listar() {
        return salaDao.findAll().stream().map(SalaService::toDto).toList();
    }

    public SalaDto obtener(long id) {
        return toDto(salaDao.findById(id).orElseThrow(() -> new NotFoundException("Sala no encontrada")));
    }

    public SalaDto crear(SalaDto dto) {
        Sala nueva = validar(null, dto);
        try {
            return toDto(salaDao.insert(nueva));
        } catch (ConstraintViolationException e) {
            throw new ConflictException("Ya existe una sala con ese nombre");
        }
    }

    public SalaDto actualizar(long id, SalaDto dto) {
        Sala sala = validar(id, dto);
        return tx.transactional(() -> {
            salaDao.findById(id).orElseThrow(() -> new NotFoundException("Sala no encontrada"));
            // Regla: no se puede reducir el aforo por debajo de lo ya comprometido en torneos activos
            for (Torneo t : torneoDao.findBySala(id)) {
                if (t.estado().isActivo() && t.maxParticipantes() > sala.aforo()) {
                    throw new ConflictException("El torneo «" + t.nombre() + "» necesita un aforo de "
                            + t.maxParticipantes() + " personas");
                }
            }
            try {
                salaDao.update(sala);
            } catch (ConstraintViolationException e) {
                throw new ConflictException("Ya existe una sala con ese nombre");
            }
            return toDto(sala);
        });
    }

    public void eliminar(long id) {
        try {
            if (!salaDao.delete(id)) {
                throw new NotFoundException("Sala no encontrada");
            }
        } catch (ConstraintViolationException e) {
            throw new ConflictException("No se puede eliminar: la sala tiene torneos asociados");
        }
    }

    private static Sala validar(Long id, SalaDto dto) {
        if (dto == null) {
            throw new com.arenahub.exception.ValidationException("Cuerpo de la petición vacío");
        }
        return new Sala(id, Validations.text("nombre", dto.nombre(), 2, 100), Validations.range("aforo", dto.aforo(), 1, 1000));
    }

    private static SalaDto toDto(Sala s) {
        return new SalaDto(s.id(), s.nombre(), s.aforo());
    }
}
