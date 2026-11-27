package com.arenahub.dao;

import com.arenahub.exception.ConstraintViolationException;
import com.arenahub.exception.ConstraintViolationException.Kind;
import com.arenahub.exception.DataAccessException;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Utilidades JDBC comunes: SIEMPRE PreparedStatement y try-with-resources. */
abstract class BaseJdbcDao {

    @FunctionalInterface
    interface Binder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    @FunctionalInterface
    interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    protected static final Binder NO_PARAMS = ps -> { };

    protected final TransactionManager tx;

    protected BaseJdbcDao(TransactionManager tx) {
        this.tx = tx;
    }

    protected <T> List<T> queryList(String sql, Binder binder, RowMapper<T> mapper) {
        return run(sql, conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                binder.bind(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    List<T> result = new ArrayList<>();
                    while (rs.next()) {
                        result.add(mapper.map(rs));
                    }
                    return result;
                }
            }
        });
    }

    protected <T> Optional<T> queryOne(String sql, Binder binder, RowMapper<T> mapper) {
        List<T> rows = queryList(sql, binder, mapper);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    protected int queryInt(String sql, Binder binder) {
        return queryOne(sql, binder, rs -> rs.getInt(1)).orElse(0);
    }

    protected int update(String sql, Binder binder) {
        return run(sql, conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                binder.bind(ps);
                return ps.executeUpdate();
            }
        });
    }

    protected long insertReturningKey(String sql, Binder binder) {
        return run(sql, conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                binder.bind(ps);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        return keys.getLong(1);
                    }
                    throw new SQLException("La inserción no devolvió clave generada");
                }
            }
        });
    }

    private <R> R run(String sql, SqlFunction<java.sql.Connection, R> work) {
        try {
            return tx.withConnection(work);
        } catch (SQLException e) {
            throw translate(sql, e);
        }
    }

    /** Traduce SQLException (específica del driver) a excepciones propias de la aplicación. */
    static DataAccessException translate(String sql, SQLException e) {
        String state = e.getSQLState();
        if (state != null && state.startsWith("23")) {
            int code = e.getErrorCode();
            boolean duplicate = "23505".equals(state) || code == 1062;
            boolean fk = "23506".equals(state) || "23503".equals(state) || code == 1451 || code == 1452;
            Kind kind = duplicate ? Kind.DUPLICATE : fk ? Kind.FOREIGN_KEY : Kind.OTHER;
            return new ConstraintViolationException(kind, "Restricción de integridad violada", e);
        }
        return new DataAccessException("Error ejecutando SQL: " + sql, e);
    }
}
