package com.arenahub.web;

import com.arenahub.dto.AsignacionRequest;
import com.arenahub.dto.EstadoRequest;
import com.arenahub.dto.InscripcionRequest;
import com.arenahub.dto.TorneoDto;
import com.arenahub.exception.NotFoundException;
import com.arenahub.service.TorneoService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * CRUD de torneos + subrecursos:
 * <pre>
 *   GET    /api/torneos/{id}/detalle
 *   POST   /api/torneos/{id}/inscripciones           {jugadorId}
 *   DELETE /api/torneos/{id}/inscripciones/{jugadorId}
 *   PUT    /api/torneos/{id}/material                {materialId, cantidad}
 *   DELETE /api/torneos/{id}/material/{materialId}
 *   PUT    /api/torneos/{id}/estado                  {estado}
 * </pre>
 */
@WebServlet(name = "TorneoServlet", urlPatterns = "/api/torneos/*")
public class TorneoServlet extends CrudServlet<TorneoDto> {

    private TorneoService service;

    public TorneoServlet() {
        super(TorneoDto.class);
    }

    @Override
    public void init() {
        this.service = services().torneoService();
    }

    @Override
    protected List<TorneoDto> listar() {
        return service.listar();
    }

    @Override
    protected TorneoDto obtener(long id) {
        return service.obtener(id);
    }

    @Override
    protected TorneoDto crear(TorneoDto dto) {
        return service.crear(dto);
    }

    @Override
    protected TorneoDto actualizar(long id, TorneoDto dto) {
        return service.actualizar(id, dto);
    }

    @Override
    protected void eliminar(long id) {
        service.eliminar(id);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String[] seg = segments(req);
        if (seg.length == 2 && seg[1].equals("detalle")) {
            ok(resp, service.detalle(parseId(seg[0])));
        } else {
            super.doGet(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String[] seg = segments(req);
        if (seg.length == 2 && seg[1].equals("inscripciones")) {
            InscripcionRequest body = readBody(req, InscripcionRequest.class);
            created(resp, service.inscribir(parseId(seg[0]), body.jugadorId()));
        } else {
            super.doPost(req, resp);
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String[] seg = segments(req);
        if (seg.length == 2 && seg[1].equals("material")) {
            AsignacionRequest body = readBody(req, AsignacionRequest.class);
            ok(resp, service.asignarMaterial(parseId(seg[0]), body.materialId(), body.cantidad()));
        } else if (seg.length == 2 && seg[1].equals("estado")) {
            EstadoRequest body = readBody(req, EstadoRequest.class);
            ok(resp, service.cambiarEstado(parseId(seg[0]), body.estado()));
        } else {
            super.doPut(req, resp);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String[] seg = segments(req);
        if (seg.length == 3 && seg[1].equals("inscripciones")) {
            ok(resp, service.cancelarInscripcion(parseId(seg[0]), parseId(seg[2])));
        } else if (seg.length == 3 && seg[1].equals("material")) {
            ok(resp, service.quitarMaterial(parseId(seg[0]), parseId(seg[2])));
        } else if (seg.length > 1) {
            throw new NotFoundException("Ruta no encontrada");
        } else {
            super.doDelete(req, resp);
        }
    }
}
