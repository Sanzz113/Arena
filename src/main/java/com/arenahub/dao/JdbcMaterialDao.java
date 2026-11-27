package com.arenahub.dao;

import com.arenahub.model.Material;

import java.util.List;
import java.util.Optional;

public class JdbcMaterialDao extends BaseJdbcDao implements MaterialDao {

    private static final RowMapper<Material> MAPPER =
            rs -> new Material(rs.getLong("id"), rs.getString("nombre"), rs.getInt("stock_total"));

    public JdbcMaterialDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    public List<Material> findAll() {
        return queryList("SELECT id, nombre, stock_total FROM materiales ORDER BY nombre", NO_PARAMS, MAPPER);
    }

    @Override
    public Optional<Material> findById(long id) {
        return queryOne("SELECT id, nombre, stock_total FROM materiales WHERE id = ?",
                ps -> ps.setLong(1, id), MAPPER);
    }

    @Override
    public Optional<Material> findByIdForUpdate(long id) {
        return queryOne("SELECT id, nombre, stock_total FROM materiales WHERE id = ? FOR UPDATE",
                ps -> ps.setLong(1, id), MAPPER);
    }

    @Override
    public int cantidadAsignadaActiva(long materialId) {
        return queryInt("SELECT COALESCE(SUM(a.cantidad), 0) FROM asignaciones_material a "
                        + "JOIN torneos t ON t.id = a.torneo_id "
                        + "WHERE a.material_id = ? AND t.estado IN ('PROGRAMADO', 'EN_CURSO')",
                ps -> ps.setLong(1, materialId));
    }

    @Override
    public Material insert(Material m) {
        long id = insertReturningKey("INSERT INTO materiales (nombre, stock_total) VALUES (?, ?)", ps -> {
            ps.setString(1, m.nombre());
            ps.setInt(2, m.stockTotal());
        });
        return new Material(id, m.nombre(), m.stockTotal());
    }

    @Override
    public boolean update(Material m) {
        return update("UPDATE materiales SET nombre = ?, stock_total = ? WHERE id = ?", ps -> {
            ps.setString(1, m.nombre());
            ps.setInt(2, m.stockTotal());
            ps.setLong(3, m.id());
        }) > 0;
    }

    @Override
    public boolean delete(long id) {
        return update("DELETE FROM materiales WHERE id = ?", ps -> ps.setLong(1, id)) > 0;
    }
}
