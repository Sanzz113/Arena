package com.arenahub.dao;

import com.arenahub.exception.DataAccessException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

/**
 * Gestiona conexiones y transacciones.
 * <ul>
 *   <li>Fuera de una transacción cada operación usa su propia conexión (try-with-resources).</li>
 *   <li>Dentro de {@link #transactional(Supplier)} todas las operaciones comparten la misma
 *       conexión: commit si todo va bien, rollback ante cualquier excepción.</li>
 * </ul>
 */
public class TransactionManager {

    private final DataSource dataSource;
    private final ThreadLocal<Connection> current = new ThreadLocal<>();

    public TransactionManager(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public <R> R withConnection(SqlFunction<Connection, R> work) throws SQLException {
        Connection shared = current.get();
        if (shared != null) {
            return work.apply(shared);
        }
        try (Connection conn = dataSource.getConnection()) {
            return work.apply(conn);
        }
    }

    public <R> R transactional(Supplier<R> work) {
        if (current.get() != null) {
            return work.get(); // ya hay una transacción abierta: nos unimos a ella
        }
        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);
            current.set(conn);
            R result = work.get();
            conn.commit();
            return result;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new DataAccessException("Error gestionando la transacción", e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            current.remove();
            closeQuietly(conn);
        }
    }

    private static void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
                // no hay nada más que hacer
            }
        }
    }

    private static void closeQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
                conn.close();
            } catch (SQLException ignored) {
                // no hay nada más que hacer
            }
        }
    }
}
