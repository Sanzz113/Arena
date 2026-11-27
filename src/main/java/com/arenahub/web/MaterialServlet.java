package com.arenahub.web;

import com.arenahub.dto.MaterialDto;
import com.arenahub.service.MaterialService;
import jakarta.servlet.annotation.WebServlet;

import java.util.List;

@WebServlet(name = "MaterialServlet", urlPatterns = "/api/material/*")
public class MaterialServlet extends CrudServlet<MaterialDto> {

    private MaterialService service;

    public MaterialServlet() {
        super(MaterialDto.class);
    }

    @Override
    public void init() {
        this.service = services().materialService();
    }

    @Override
    protected List<MaterialDto> listar() {
        return service.listar();
    }

    @Override
    protected MaterialDto obtener(long id) {
        return service.obtener(id);
    }

    @Override
    protected MaterialDto crear(MaterialDto dto) {
        return service.crear(dto);
    }

    @Override
    protected MaterialDto actualizar(long id, MaterialDto dto) {
        return service.actualizar(id, dto);
    }

    @Override
    protected void eliminar(long id) {
        service.eliminar(id);
    }
}
