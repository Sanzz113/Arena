package com.arenahub.web;

import com.arenahub.exception.NotFoundException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/** Controlador REST genérico: GET /, GET /{id}, POST /, PUT /{id}, DELETE /{id}. */
public abstract class CrudServlet<D> extends ApiServlet {

    private final Class<D> dtoClass;

    protected CrudServlet(Class<D> dtoClass) {
        this.dtoClass = dtoClass;
    }

    protected abstract List<D> listar();

    protected abstract D obtener(long id);

    protected abstract D crear(D dto);

    protected abstract D actualizar(long id, D dto);

    protected abstract void eliminar(long id);

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String[] seg = segments(req);
        if (seg.length == 0) {
            ok(resp, listar());
        } else if (seg.length == 1) {
            ok(resp, obtener(parseId(seg[0])));
        } else {
            throw new NotFoundException("Ruta no encontrada");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (segments(req).length != 0) {
            throw new NotFoundException("Ruta no encontrada");
        }
        created(resp, crear(readBody(req, dtoClass)));
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String[] seg = segments(req);
        if (seg.length != 1) {
            throw new NotFoundException("Ruta no encontrada");
        }
        ok(resp, actualizar(parseId(seg[0]), readBody(req, dtoClass)));
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String[] seg = segments(req);
        if (seg.length != 1) {
            throw new NotFoundException("Ruta no encontrada");
        }
        eliminar(parseId(seg[0]));
        noContent(resp);
    }
}
