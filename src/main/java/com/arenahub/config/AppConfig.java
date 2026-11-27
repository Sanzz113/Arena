package com.arenahub.config;

import java.util.function.Function;

/**
 * Configuración externalizada: todo se lee de variables de entorno (inyectadas por Docker Compose
 * desde el archivo .env). No existen credenciales ni URLs en el código fuente.
 */
public final class AppConfig {

    private final String dbUrl;
    private final String dbUser;
    private final String dbPassword;
    private final int poolSize;

    private AppConfig(String dbUrl, String dbUser, String dbPassword, int poolSize) {
        this.dbUrl = dbUrl;
        this.dbUser = dbUser;
        this.dbPassword = dbPassword;
        this.poolSize = poolSize;
    }

    public static AppConfig fromEnv() {
        return from(System::getenv);
    }

    /** Permite inyectar un proveedor de variables (útil en tests). */
    public static AppConfig from(Function<String, String> env) {
        String poolRaw = env.apply("DB_POOL_SIZE");
        int pool = 10;
        if (poolRaw != null && !poolRaw.isBlank()) {
            try {
                pool = Integer.parseInt(poolRaw.trim());
            } catch (NumberFormatException e) {
                throw new IllegalStateException("DB_POOL_SIZE debe ser un número entero", e);
            }
        }
        return new AppConfig(required(env, "DB_URL"), required(env, "DB_USER"), required(env, "DB_PASSWORD"), pool);
    }

    private static String required(Function<String, String> env, String name) {
        String value = env.apply(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Falta la variable de entorno obligatoria: " + name);
        }
        return value;
    }

    public String dbUrl() {
        return dbUrl;
    }

    public String dbUser() {
        return dbUser;
    }

    public String dbPassword() {
        return dbPassword;
    }

    public int poolSize() {
        return poolSize;
    }
}
