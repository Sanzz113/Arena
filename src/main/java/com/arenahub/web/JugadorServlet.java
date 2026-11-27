package com.arenahub.web;

import com.arenahub.dto.JugadorDto;
import com.arenahub.service.JugadorService;
import jakarta.servlet.annotation.WebServlet;

import java.util.List;

@WebServlet(name = "JugadorServlet", urlPatterns = "/api/jugadores/*")
public class JugadorServlet extends CrudServlet<JugadorDto> {

    private JugadorService service;

    public JugadorServlet() {
        super(JugadorDto.class);
    }

    @Override
    public void init() {
        this.service = services().jugadorService();
    }

    @Override
    protected List<JugadorDto> listar() {
        return service.listar();
    }

    @Override
    protected JugadorDto obtener(long id) {
        return service.obtener(id);
    }

    @Override
    protected JugadorDto crear(JugadorDto dto) {
        return service.crear(dto);
    }

    @Override
    protected JugadorDto actualizar(long id, JugadorDto dto) {
        return service.actualizar(id, dto);
    }

    @Override
    protected void eliminar(long id) {
        service.eliminar(id);
    }
}
