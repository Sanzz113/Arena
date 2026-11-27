package com.arenahub.dao;

import org.h2.jdbcx.JdbcDataSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

/** Crea una base de datos H2 en memoria (modo MySQL) con el mismo DDL que init.sql. */
public final class TestDb {

    private TestDb() { }

    public static DataSource create() {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        ds.setUser("sa");
        ds.setPassword("");
        try (InputStream in = TestDb.class.getResourceAsStream("/schema.sql");
             Connection conn = ds.getConnection();
             Statement st = conn.createStatement()) {
            if (in == null) {
                throw new IllegalStateException("No se encuentra schema.sql en el classpath de test");
            }
            String script = new String(in.readAllBytes(), StandardCharsets.UTF_8)
                    .replaceAll("(?m)^--.*$", "");
            for (String sql : script.split(";")) {
                if (!sql.isBlank()) {
                    st.execute(sql);
                }
            }
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("No se pudo crear el esquema de test", e);
        }
        return ds;
    }
}
