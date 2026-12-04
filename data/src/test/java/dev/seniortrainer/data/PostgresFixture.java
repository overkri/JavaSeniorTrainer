package dev.seniortrainer.data;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.sql.DataSource;

/**
 * Один PostgreSQL-контейнер на весь тестовый JVM.
 */
public final class PostgresFixture {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine")
            .withDatabaseName("trainer")
            .withUsername("trainer")
            .withPassword("trainer");

    static {
        POSTGRES.start();
    }

    private static final HikariDataSource DATA_SOURCE = createDataSource();

    private PostgresFixture() {
    }

    public static DataSource dataSource() {
        return DATA_SOURCE;
    }

    private static HikariDataSource createDataSource() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(POSTGRES.getJdbcUrl());
        config.setUsername(POSTGRES.getUsername());
        config.setPassword(POSTGRES.getPassword());
        config.setMaximumPoolSize(16);
        config.setConnectionTimeout(5_000);
        config.setConnectionInitSql("set lock_timeout = '5s'");
        config.setPoolName("data-lab-pool");
        return new HikariDataSource(config);
    }
}
