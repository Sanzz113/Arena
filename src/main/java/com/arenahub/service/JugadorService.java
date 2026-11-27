package com.arenahub.service;

import com.arenahub.dao.JugadorDao;
import com.arenahub.dto.JugadorDto;
import com.arenahub.exception.ConflictException;
import com.arenahub.exception.ConstraintViolationException;
import com.arenahub.exception.NotFoundException;
import com.arenahub.exception.ValidationException;
import com.arenahub.model.Jugador;

import java.util.List;

public class JugadorService {

    private final JugadorDao jugadorDao;

    public JugadorService(JugadorDao jugadorDao) {
        this.jugadorDao = jugadorDao;
    }

    public List<JugadorDto> listar() {
        return jugadorDao.findAll().stream().map(JugadorService::toDto).toList();
    }

    public JugadorDto obtener(long id) {
        return toDto(jugadorDao.findById(id).orElseThrow(() -> new NotFoundException("Jugador no encontrado")));
    }

    public JugadorDto crear(JugadorDto dto) {
        Jugador nuevo = validar(null, dto);
        try {
            return toDto(jugadorDao.insert(nuevo));
        } catch (ConstraintViolationException e) {
            throw new ConflictException("El nick o el email ya están registrados");
        }
    }

    public JugadorDto actualizar(long id, JugadorDto dto) {
        Jugador jugador = validar(id, dto);
        try {
            if (!jugadorDao.update(jugador)) {
                throw new NotFoundException("Jugador no encontrado");
            }
        } catch (ConstraintViolationException e) {
            throw new ConflictException("El nick o el email ya están registrados");
        }
        return toDto(jugador);
    }

    public void eliminar(long id) {
        if (!jugadorDao.delete(id)) {
            throw new NotFoundException("Jugador no encontrado");
        }
    }

    private static Jugador validar(Long id, JugadorDto dto) {
        if (dto == null) {
            throw new ValidationException("Cuerpo de la petición vacío");
        }
        String nick = Validations.text("nick", dto.nick(), 3, 30);
        if (!nick.matches("[A-Za-z0-9_.-]+")) {
            throw new ValidationException("El nick solo admite letras, números, '_', '.' y '-'");
        }
        return new Jugador(id, nick, Validations.email(dto.email()));
    }

    private static JugadorDto toDto(Jugador j) {
        return new JugadorDto(j.id(), j.nick(), j.email());
    }
}
