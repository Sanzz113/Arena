package com.arenahub.config;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AppConfigTest {

    @Test
    void leeLaConfiguracionDelEntorno() {
        AppConfig cfg = AppConfig.from(Map.of(
                "DB_URL", "jdbc:test://host/db", "DB_USER", "u", "DB_PASSWORD", "p", "DB_POOL_SIZE", "4")::get);

        assertEquals("jdbc:test://host/db", cfg.dbUrl());
        assertEquals("u", cfg.dbUser());
        assertEquals("p", cfg.dbPassword());
        assertEquals(4, cfg.poolSize());
    }

    @Test
    void poolPorDefectoSiNoSeIndica() {
        AppConfig cfg = AppConfig.from(Map.of("DB_URL", "x", "DB_USER", "u", "DB_PASSWORD", "p")::get);
        assertEquals(10, cfg.poolSize());
    }

    @Test
    void faltaUnaVariableObligatoria() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> AppConfig.from(Map.of("DB_URL", "x", "DB_USER", "u")::get));
        assertEquals("Falta la variable de entorno obligatoria: DB_PASSWORD", ex.getMessage());
    }

    @Test
    void poolNoNumericoEsError() {
        assertThrows(IllegalStateException.class, () -> AppConfig.from(
                Map.of("DB_URL", "x", "DB_USER", "u", "DB_PASSWORD", "p", "DB_POOL_SIZE", "abc")::get));
    }
}
