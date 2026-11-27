package com.arenahub.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

/** Arranque/parada de la aplicación: crea el pool de conexiones y el registro de servicios. */
@WebListener
public class AppContextListener implements ServletContextListener {

    private HikariDataSource dataSource;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        ServletContext ctx = event.getServletContext();
        AppConfig config = AppConfig.fromEnv();

        HikariConfig hikari = new HikariConfig();
        // En Tomcat el driver va dentro del WAR y DriverManager no lo descubre solo ("No suitable driver"):
        // se indica la clase explícitamente.
        hikari.setDriverClassName("com.mysql.cj.jdbc.Driver");
        hikari.setJdbcUrl(config.dbUrl());
        hikari.setUsername(config.dbUser());
        hikari.setPassword(config.dbPassword());
        hikari.setMaximumPoolSize(config.poolSize());
        hikari.setPoolName("arenahub-pool");
        // Reintenta durante 60 s si la BD aún no está lista (arranque conjunto con Docker)
        hikari.setInitializationFailTimeout(60_000);

        dataSource = new HikariDataSource(hikari);
        ctx.setAttribute(ServiceRegistry.ATTRIBUTE, new ServiceRegistry(dataSource));
        ctx.log("Arena & Tabletop Hub iniciado correctamente");
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (dataSource != null) {
            dataSource.close();
        }
    }
}
