package com.arenahub.dao;

import com.arenahub.model.Sala;

import java.util.List;
import java.util.Optional;

public class JdbcSalaDao extends BaseJdbcDao implements SalaDao {

    private static final RowMapper<Sala> MAPPER =
            rs -> new Sala(rs.getLong("id"), rs.getString("nombre"), rs.getInt("aforo"));

    public JdbcSalaDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    public List<Sala> findAll() {
        return queryList("SELECT id, nombre, aforo FROM salas ORDER BY nombre", NO_PARAMS, MAPPER);
    }

    @Override
    public Optional<Sala> findById(long id) {
        return queryOne("SELECT id, nombre, aforo FROM salas WHERE id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    @Override
    public Sala insert(Sala s) {
        long id = insertReturningKey("INSERT INTO salas (nombre, aforo) VALUES (?, ?)", ps -> {
            ps.setString(1, s.nombre());
            ps.setInt(2, s.aforo());
        });
        return new Sala(id, s.nombre(), s.aforo());
    }

    @Override
    public boolean update(Sala s) {
        return update("UPDATE salas SET nombre = ?, aforo = ? WHERE id = ?", ps -> {
            ps.setString(1, s.nombre());
            ps.setInt(2, s.aforo());
            ps.setLong(3, s.id());
        }) > 0;
    }

    @Override
    public boolean delete(long id) {
        return update("DELETE FROM salas WHERE id = ?", ps -> ps.setLong(1, id)) > 0;
    }
}
