package com.arenahub.web;

import com.arenahub.config.ServiceRegistry;
import com.arenahub.dto.ErrorResponse;
import com.arenahub.exception.ConflictException;
import com.arenahub.exception.ConstraintViolationException;
import com.arenahub.exception.NotFoundException;
import com.arenahub.exception.ValidationException;
import com.google.gson.JsonParseException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Base de los controladores REST: JSON UTF-8, traducción de excepciones a códigos HTTP
 * semánticos (400, 404, 409, 500). Los controladores NO contienen lógica de negocio ni SQL.
 */
public abstract class ApiServlet extends HttpServlet {

    protected ServiceRegistry services() {
        return (ServiceRegistry) getServletContext().getAttribute(ServiceRegistry.ATTRIBUTE);
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resp.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resp.setContentType("application/json");
        resp.setHeader("Cache-Control", "no-store");
        try {
            super.service(req, resp);
        } catch (ValidationException e) {
            error(resp, HttpServletResponse.SC_BAD_REQUEST, "Solicitud inválida", e.getMessage());
        } catch (JsonParseException e) {
            error(resp, HttpServletResponse.SC_BAD_REQUEST, "JSON inválido", e.getMessage());
        } catch (NotFoundException e) {
            error(resp, HttpServletResponse.SC_NOT_FOUND, "No encontrado", e.getMessage());
        } catch (ConflictException e) {
            error(resp, HttpServletResponse.SC_CONFLICT, "Conflicto", e.getMessage());
        } catch (ConstraintViolationException e) {
            error(resp, HttpServletResponse.SC_CONFLICT, "Conflicto", "La operación viola una restricción de integridad");
        } catch (RuntimeException e) {
            getServletContext().log("Error interno en " + req.getMethod() + " " + req.getRequestURI(), e);
            error(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Error interno",
                    "Se ha producido un error inesperado. Inténtalo de nuevo más tarde.");
        }
    }

    /** Segmentos de la ruta tras el patrón del servlet: /api/torneos/3/inscripciones → [3, inscripciones]. */
    protected String[] segments(HttpServletRequest req) {
        String path = req.getPathInfo();
        if (path == null || path.equals("/")) {
            return new String[0];
        }
        return path.substring(1).split("/");
    }

    protected long parseId(String raw) {
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new ValidationException("El identificador '" + raw + "' no es válido");
        }
    }

    protected <T> T readBody(HttpServletRequest req, Class<T> type) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = req.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        if (sb.toString().isBlank()) {
            throw new ValidationException("El cuerpo de la petición está vacío");
        }
        T body = GsonFactory.gson().fromJson(sb.toString(), type);
        if (body == null) {
            throw new ValidationException("El cuerpo de la petición no es válido");
        }
        return body;
    }

    protected void json(HttpServletResponse resp, int status, Object body) throws IOException {
        resp.setStatus(status);
        resp.getWriter().write(GsonFactory.gson().toJson(body));
    }

    protected void ok(HttpServletResponse resp, Object body) throws IOException {
        json(resp, HttpServletResponse.SC_OK, body);
    }

    protected void created(HttpServletResponse resp, Object body) throws IOException {
        json(resp, HttpServletResponse.SC_CREATED, body);
    }

    protected void noContent(HttpServletResponse resp) {
        resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    protected void error(HttpServletResponse resp, int status, String error, String message) throws IOException {
        json(resp, status, new ErrorResponse(status, error, message));
    }
}
