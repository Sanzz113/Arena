package com.arenahub.service;

import com.arenahub.dao.MaterialDao;
import com.arenahub.dao.TransactionManager;
import com.arenahub.dto.MaterialDto;
import com.arenahub.exception.ConflictException;
import com.arenahub.exception.ConstraintViolationException;
import com.arenahub.exception.NotFoundException;
import com.arenahub.exception.ValidationException;
import com.arenahub.model.Material;

import java.util.List;

public class MaterialService {

    private final TransactionManager tx;
    private final MaterialDao materialDao;

    public MaterialService(TransactionManager tx, MaterialDao materialDao) {
        this.tx = tx;
        this.materialDao = materialDao;
    }

    public List<MaterialDto> listar() {
        return materialDao.findAll().stream().map(this::toDto).toList();
    }

    public MaterialDto obtener(long id) {
        return toDto(materialDao.findById(id).orElseThrow(() -> new NotFoundException("Material no encontrado")));
    }

    public MaterialDto crear(MaterialDto dto) {
        Material nuevo = validar(null, dto);
        try {
            return toDto(materialDao.insert(nuevo));
        } catch (ConstraintViolationException e) {
            throw new ConflictException("Ya existe un material con ese nombre");
        }
    }

    public MaterialDto actualizar(long id, MaterialDto dto) {
        Material material = validar(id, dto);
        return tx.transactional(() -> {
            materialDao.findByIdForUpdate(id).orElseThrow(() -> new NotFoundException("Material no encontrado"));
            int reservado = materialDao.cantidadAsignadaActiva(id);
            if (material.stockTotal() < reservado) {
                throw new ConflictException("No se puede dejar el stock en " + material.stockTotal()
                        + ": hay " + reservado + " unidades reservadas por torneos activos");
            }
            try {
                materialDao.update(material);
            } catch (ConstraintViolationException e) {
                throw new ConflictException("Ya existe un material con ese nombre");
            }
            return toDto(material);
        });
    }

    public void eliminar(long id) {
        try {
            if (!materialDao.delete(id)) {
                throw new NotFoundException("Material no encontrado");
            }
        } catch (ConstraintViolationException e) {
            throw new ConflictException("No se puede eliminar: el material está asignado a algún torneo");
        }
    }

    private static Material validar(Long id, MaterialDto dto) {
        if (dto == null) {
            throw new ValidationException("Cuerpo de la petición vacío");
        }
        return new Material(id, Validations.text("nombre", dto.nombre(), 2, 100),
                Validations.range("stockTotal", dto.stockTotal(), 0, 100000));
    }

    private MaterialDto toDto(Material m) {
        int disponible = m.stockTotal() - materialDao.cantidadAsignadaActiva(m.id());
        return new MaterialDto(m.id(), m.nombre(), m.stockTotal(), disponible);
    }
}
