package dev.seniortrainer.data.tx;

import dev.seniortrainer.data.PostgresFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

@Timeout(15)
class IsolationLabTest {

    private IsolationLab lab;

    @BeforeEach
    void setUp() throws SQLException {
        try (Connection connection = PostgresFixture.dataSource().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("drop table if exists accounts");
            statement.execute("create table accounts(id bigint primary key, balance bigint not null)");
            statement.execute("insert into accounts values (1, 100)");
        }
        lab = new IsolationLab(PostgresFixture.dataSource());
    }

    @Test
    void readCommittedSeesNonRepeatableRead() throws SQLException {
        assertThat(lab.readTwiceWithConcurrentUpdate(Isolation.READ_COMMITTED))
                .containsExactly(100L, 200L);
    }

    @Test
    void repeatableReadPreventsNonRepeatableRead() throws SQLException {
        assertThat(lab.readTwiceWithConcurrentUpdate(Isolation.REPEATABLE_READ))
                .containsExactly(100L, 100L);
    }

    @Test
    void readCommittedSeesPhantomRow() throws SQLException {
        assertThat(lab.countRangeWithConcurrentInsert(Isolation.READ_COMMITTED))
                .containsExactly(1L, 2L);
    }

    @Test
    void repeatableReadPreventsPhantomRow() throws SQLException {
        assertThat(lab.countRangeWithConcurrentInsert(Isolation.REPEATABLE_READ))
                .containsExactly(1L, 1L);
    }
}
