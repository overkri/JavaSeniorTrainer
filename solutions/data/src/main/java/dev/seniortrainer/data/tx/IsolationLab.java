package dev.seniortrainer.data.tx;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class IsolationLab {

    private final DataSource dataSource;

    public IsolationLab(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<Long> readTwiceWithConcurrentUpdate(Isolation isolation) throws SQLException {
        try (Connection reader = dataSource.getConnection();
             Connection writer = dataSource.getConnection()) {
            reader.setTransactionIsolation(isolation.jdbcLevel());
            reader.setAutoCommit(false);
            writer.setAutoCommit(false);
            try {
                long first = readBalance(reader, 1);

                try (PreparedStatement update = writer.prepareStatement(
                        "update accounts set balance = 200 where id = 1")) {
                    update.executeUpdate();
                }
                writer.commit();

                long second = readBalance(reader, 1);
                reader.commit();
                return List.of(first, second);
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(reader);
                rollbackQuietly(writer);
                throw e;
            }
        }
    }

    public List<Long> countRangeWithConcurrentInsert(Isolation isolation) throws SQLException {
        try (Connection reader = dataSource.getConnection();
             Connection writer = dataSource.getConnection()) {
            reader.setTransactionIsolation(isolation.jdbcLevel());
            reader.setAutoCommit(false);
            writer.setAutoCommit(false);
            try {
                long first = countPositive(reader);

                try (PreparedStatement insert = writer.prepareStatement(
                        "insert into accounts(id, balance) values (2, 50)")) {
                    insert.executeUpdate();
                }
                writer.commit();

                long second = countPositive(reader);
                reader.commit();
                return List.of(first, second);
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(reader);
                rollbackQuietly(writer);
                throw e;
            }
        }
    }

    private static long readBalance(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "select balance from accounts where id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new IllegalStateException("account not found: " + id);
                }
                return resultSet.getLong(1);
            }
        }
    }

    private static long countPositive(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "select count(*) from accounts where balance > 0");
             ResultSet resultSet = statement.executeQuery()) {
            resultSet.next();
            return resultSet.getLong(1);
        }
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // исходное исключение важнее
        }
    }
}
