package com.arenahub.dao;

import com.arenahub.model.Jugador;

import java.util.List;

public class JdbcInscripcionDao extends BaseJdbcDao implements InscripcionDao {

    public JdbcInscripcionDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    public void insert(long torneoId, long jugadorId) {
        update("INSERT INTO inscripciones (torneo_id, jugador_id) VALUES (?, ?)", ps -> {
            ps.setLong(1, torneoId);
            ps.setLong(2, jugadorId);
        });
    }

    @Override
    public boolean delete(long torneoId, long jugadorId) {
        return update("DELETE FROM inscripciones WHERE torneo_id = ? AND jugador_id = ?", ps -> {
            ps.setLong(1, torneoId);
            ps.setLong(2, jugadorId);
        }) > 0;
    }

    @Override
    public boolean exists(long torneoId, long jugadorId) {
        return queryInt("SELECT COUNT(*) FROM inscripciones WHERE torneo_id = ? AND jugador_id = ?", ps -> {
            ps.setLong(1, torneoId);
            ps.setLong(2, jugadorId);
        }) > 0;
    }

    @Override
    public int countByTorneo(long torneoId) {
        return queryInt("SELECT COUNT(*) FROM inscripciones WHERE torneo_id = ?", ps -> ps.setLong(1, torneoId));
    }

    @Override
    public List<Jugador> findJugadoresByTorneo(long torneoId) {
        return queryList("SELECT j.id, j.nick, j.email FROM jugadores j "
                        + "JOIN inscripciones i ON i.jugador_id = j.id "
                        + "WHERE i.torneo_id = ? ORDER BY i.fecha_inscripcion, j.nick",
                ps -> ps.setLong(1, torneoId),
                rs -> new Jugador(rs.getLong("id"), rs.getString("nick"), rs.getString("email")));
    }
}
