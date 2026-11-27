package com.arenahub.dao;

import com.arenahub.model.EstadoTorneo;
import com.arenahub.model.Torneo;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class JdbcTorneoDao extends BaseJdbcDao implements TorneoDao {

    private static final String COLUMNS =
            "id, nombre, juego, fecha, duracion_min, max_participantes, sala_id, estado";

    private static final RowMapper<Torneo> MAPPER = rs -> new Torneo(
            rs.getLong("id"),
            rs.getString("nombre"),
            rs.getString("juego"),
            rs.getObject("fecha", LocalDateTime.class),
            rs.getInt("duracion_min"),
            rs.getInt("max_participantes"),
            rs.getLong("sala_id"),
            EstadoTorneo.valueOf(rs.getString("estado")));

    public JdbcTorneoDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    public List<Torneo> findAll() {
        return queryList("SELECT " + COLUMNS + " FROM torneos ORDER BY fecha", NO_PARAMS, MAPPER);
    }

    @Override
    public Optional<Torneo> findById(long id) {
        return queryOne("SELECT " + COLUMNS + " FROM torneos WHERE id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    @Override
    public Optional<Torneo> findByIdForUpdate(long id) {
        return queryOne("SELECT " + COLUMNS + " FROM torneos WHERE id = ? FOR UPDATE",
                ps -> ps.setLong(1, id), MAPPER);
    }

    @Override
    public List<Torneo> findBySala(long salaId) {
        return queryList("SELECT " + COLUMNS + " FROM torneos WHERE sala_id = ? ORDER BY fecha",
                ps -> ps.setLong(1, salaId), MAPPER);
    }

    @Override
    public Torneo insert(Torneo t) {
        long id = insertReturningKey(
                "INSERT INTO torneos (nombre, juego, fecha, duracion_min, max_participantes, sala_id, estado) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                ps -> {
                    ps.setString(1, t.nombre());
                    ps.setString(2, t.juego());
                    ps.setObject(3, t.fecha());
                    ps.setInt(4, t.duracionMin());
                    ps.setInt(5, t.maxParticipantes());
                    ps.setLong(6, t.salaId());
                    ps.setString(7, t.estado().name());
                });
        return new Torneo(id, t.nombre(), t.juego(), t.fecha(), t.duracionMin(),
                t.maxParticipantes(), t.salaId(), t.estado());
    }

    @Override
    public boolean update(Torneo t) {
        return update("UPDATE torneos SET nombre = ?, juego = ?, fecha = ?, duracion_min = ?, "
                        + "max_participantes = ?, sala_id = ? WHERE id = ?",
                ps -> {
                    ps.setString(1, t.nombre());
                    ps.setString(2, t.juego());
                    ps.setObject(3, t.fecha());
                    ps.setInt(4, t.duracionMin());
                    ps.setInt(5, t.maxParticipantes());
                    ps.setLong(6, t.salaId());
                    ps.setLong(7, t.id());
                }) > 0;
    }

    @Override
    public boolean updateEstado(long id, EstadoTorneo estado) {
        return update("UPDATE torneos SET estado = ? WHERE id = ?", ps -> {
            ps.setString(1, estado.name());
            ps.setLong(2, id);
        }) > 0;
    }

    @Override
    public boolean delete(long id) {
        return update("DELETE FROM torneos WHERE id = ?", ps -> ps.setLong(1, id)) > 0;
    }
}
