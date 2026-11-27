package com.arenahub.dao;

import com.arenahub.model.Jugador;

import java.util.List;
import java.util.Optional;

public class JdbcJugadorDao extends BaseJdbcDao implements JugadorDao {

    private static final RowMapper<Jugador> MAPPER =
            rs -> new Jugador(rs.getLong("id"), rs.getString("nick"), rs.getString("email"));

    public JdbcJugadorDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    public List<Jugador> findAll() {
        return queryList("SELECT id, nick, email FROM jugadores ORDER BY nick", NO_PARAMS, MAPPER);
    }

    @Override
    public Optional<Jugador> findById(long id) {
        return queryOne("SELECT id, nick, email FROM jugadores WHERE id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    @Override
    public Jugador insert(Jugador j) {
        long id = insertReturningKey("INSERT INTO jugadores (nick, email) VALUES (?, ?)", ps -> {
            ps.setString(1, j.nick());
            ps.setString(2, j.email());
        });
        return new Jugador(id, j.nick(), j.email());
    }

    @Override
    public boolean update(Jugador j) {
        return update("UPDATE jugadores SET nick = ?, email = ? WHERE id = ?", ps -> {
            ps.setString(1, j.nick());
            ps.setString(2, j.email());
            ps.setLong(3, j.id());
        }) > 0;
    }

    @Override
    public boolean delete(long id) {
        return update("DELETE FROM jugadores WHERE id = ?", ps -> ps.setLong(1, id)) > 0;
    }
}
