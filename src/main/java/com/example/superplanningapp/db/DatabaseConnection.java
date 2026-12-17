package com.example.superplanningapp.db;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.github.cdimascio.dotenv.Dotenv;
import org.postgresql.ds.PGSimpleDataSource;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLNonTransientConnectionException;

public final class DatabaseConnection {
    private static HikariDataSource pool;

    private DatabaseConnection() {
    }

    public static Connection getConnection() throws SQLException {
        return pool().getConnection();
    }

    private static synchronized HikariDataSource pool() throws SQLException {
        if (pool != null) {
            return pool;
        }

        try {
            Dotenv env = Dotenv.configure().ignoreIfMissing().load();
            PGSimpleDataSource postgres = new PGSimpleDataSource();
            postgres.setServerNames(new String[]{env.get("DB_HOST", "localhost")});
            postgres.setPortNumbers(new int[]{Integer.parseInt(env.get("DB_PORT", "5432"))});
            postgres.setDatabaseName(env.get("DB_NAME", "SuperPlanningApp2"));
            postgres.setUser(env.get("DB_USER", "postgres"));
            postgres.setPassword(env.get("DB_PASSWORD", ""));
            String sslMode = env.get("DB_SSLMODE");
            if (sslMode != null && !sslMode.isBlank()) {
                postgres.setSslMode(sslMode);
            }
            String rootCert = env.get("DB_SSLROOTCERT");
            if (rootCert != null && !rootCert.isBlank()) {
                postgres.setSslRootCert(rootCert);
            }
            String prepareThreshold = env.get("DB_PREPARE_THRESHOLD");
            if (prepareThreshold != null && !prepareThreshold.isBlank()) {
                postgres.setPrepareThreshold(Integer.parseInt(prepareThreshold));
            }
            postgres.setConnectTimeout(5);

            HikariConfig config = new HikariConfig();
            config.setDataSource(postgres);
            config.setMaximumPoolSize(10);
            config.setMinimumIdle(2);
            config.setIdleTimeout(30_000);
            config.setConnectionTimeout(5_000);
            pool = new HikariDataSource(config);
            return pool;
        } catch (RuntimeException error) {
            throw new SQLNonTransientConnectionException("Не удалось подключиться к PostgreSQL", "08001", error);
        }
    }

    public static synchronized void closePool() {
        if (pool != null) {
            pool.close();
            pool = null;
        }
    }
}
