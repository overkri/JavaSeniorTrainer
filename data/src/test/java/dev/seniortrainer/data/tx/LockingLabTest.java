package dev.seniortrainer.data.tx;

import dev.seniortrainer.data.PostgresFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Timeout(30)
class LockingLabTest {

    private LockingLab lab;

    @BeforeEach
    void setUp() throws SQLException {
        try (Connection connection = PostgresFixture.dataSource().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("drop table if exists accounts");
            statement.execute("drop table if exists doctors");
            statement.execute("drop table if exists notes");
            statement.execute("create table accounts(id bigint primary key, balance bigint not null)");
            statement.execute("create table doctors(id bigint primary key, on_call boolean not null)");
            statement.execute("create table notes(id bigserial primary key, value text not null)");
            statement.execute("insert into accounts values (1, 100)");
            statement.execute("insert into doctors values (1, true), (2, true)");
        }
        lab = new LockingLab(PostgresFixture.dataSource());
    }

    @Test
    void incrementSafeSurvivesConcurrentUpdates() throws Exception {
        int threads = 10;
        int incrementsPerThread = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < incrementsPerThread; i++) {
                        lab.incrementSafe(1);
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(20, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(balance(1)).isEqualTo(200L);
    }

    @Test
    void lostUpdateDemoReproducesTheAnomaly() throws SQLException {
        assertThat(lab.lostUpdateDemo()).isEqualTo(200L);
        assertThat(balance(1)).isEqualTo(200L);
    }

    @Test
    void writeSkewDemoReproducesTheAnomaly() throws SQLException {
        assertThat(lab.writeSkewDemo()).isZero();
        assertThat(onCallCount()).isZero();
    }

    @Test
    void savepointRollsBackOnlyInnerPart() throws SQLException {
        assertThat(lab.savepointPartialRollback()).containsExactly("A", "C");

        try (Connection connection = PostgresFixture.dataSource().getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select value from notes order by id")) {
            List<String> values = new ArrayList<>();
            while (resultSet.next()) {
                values.add(resultSet.getString(1));
            }
            assertThat(values).containsExactly("A", "C");
        }
    }

    private long balance(long id) throws SQLException {
        try (Connection connection = PostgresFixture.dataSource().getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "select balance from accounts where id = " + id)) {
            resultSet.next();
            return resultSet.getLong(1);
        }
    }

    private long onCallCount() throws SQLException {
        try (Connection connection = PostgresFixture.dataSource().getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "select count(*) from doctors where on_call")) {
            resultSet.next();
            return resultSet.getLong(1);
        }
    }
}
