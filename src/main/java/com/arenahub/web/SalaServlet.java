package com.arenahub.web;

import com.arenahub.dto.SalaDto;
import com.arenahub.service.SalaService;
import jakarta.servlet.annotation.WebServlet;

import java.util.List;

@WebServlet(name = "SalaServlet", urlPatterns = "/api/salas/*")
public class SalaServlet extends CrudServlet<SalaDto> {

    private SalaService service;

    public SalaServlet() {
        super(SalaDto.class);
    }

    @Override
    public void init() {
        this.service = services().salaService();
    }

    @Override
    protected List<SalaDto> listar() {
        return service.listar();
    }

    @Override
    protected SalaDto obtener(long id) {
        return service.obtener(id);
    }

    @Override
    protected SalaDto crear(SalaDto dto) {
        return service.crear(dto);
    }

    @Override
    protected SalaDto actualizar(long id, SalaDto dto) {
        return service.actualizar(id, dto);
    }

    @Override
    protected void eliminar(long id) {
        service.eliminar(id);
    }
}
