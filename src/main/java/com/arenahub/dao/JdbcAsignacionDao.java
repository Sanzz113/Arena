package com.arenahub.dao;

import com.arenahub.model.AsignacionMaterial;

import java.util.List;

public class JdbcAsignacionDao extends BaseJdbcDao implements AsignacionDao {

    public JdbcAsignacionDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    public void upsert(long torneoId, long materialId, int cantidad) {
        int updated = update("UPDATE asignaciones_material SET cantidad = ? WHERE torneo_id = ? AND material_id = ?",
                ps -> {
                    ps.setInt(1, cantidad);
                    ps.setLong(2, torneoId);
                    ps.setLong(3, materialId);
                });
        if (updated == 0) {
            update("INSERT INTO asignaciones_material (torneo_id, material_id, cantidad) VALUES (?, ?, ?)", ps -> {
                ps.setLong(1, torneoId);
                ps.setLong(2, materialId);
                ps.setInt(3, cantidad);
            });
        }
    }

    @Override
    public boolean delete(long torneoId, long materialId) {
        return update("DELETE FROM asignaciones_material WHERE torneo_id = ? AND material_id = ?", ps -> {
            ps.setLong(1, torneoId);
            ps.setLong(2, materialId);
        }) > 0;
    }

    @Override
    public int cantidadEnTorneo(long torneoId, long materialId) {
        return queryInt("SELECT cantidad FROM asignaciones_material WHERE torneo_id = ? AND material_id = ?", ps -> {
            ps.setLong(1, torneoId);
            ps.setLong(2, materialId);
        });
    }

    @Override
    public List<AsignacionMaterial> findByTorneo(long torneoId) {
        return queryList("SELECT torneo_id, material_id, cantidad FROM asignaciones_material "
                        + "WHERE torneo_id = ? ORDER BY material_id",
                ps -> ps.setLong(1, torneoId),
                rs -> new AsignacionMaterial(rs.getLong("torneo_id"), rs.getLong("material_id"), rs.getInt("cantidad")));
    }
}
