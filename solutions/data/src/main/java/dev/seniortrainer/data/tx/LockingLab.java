package dev.seniortrainer.data.tx;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.util.ArrayList;
import java.util.List;

public final class LockingLab {

    private final DataSource dataSource;

    public LockingLab(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void incrementUnsafe(long id) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            long balance = readBalance(connection, id);
            writeBalance(connection, id, balance + 1);
            connection.commit();
        }
    }

    public void incrementSafe(long id) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(
                    "update accounts set balance = balance + 1 where id = ?")) {
                statement.setLong(1, id);
                if (statement.executeUpdate() != 1) {
                    throw new IllegalStateException("account not found: " + id);
                }
            }
            connection.commit();
        }
    }

    public long lostUpdateDemo() throws SQLException {
        try (Connection first = dataSource.getConnection();
             Connection second = dataSource.getConnection()) {
            first.setAutoCommit(false);
            second.setAutoCommit(false);
            try {
                long firstRead = readBalance(first, 1);
                long secondRead = readBalance(second, 1);

                writeBalance(first, 1, firstRead + 100);
                first.commit();

                // Второе соединение всё ещё опирается на устаревшее чтение 100.
                writeBalance(second, 1, secondRead + 100);
                second.commit();
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(first);
                rollbackQuietly(second);
                throw e;
            }
        }
        try (Connection connection = dataSource.getConnection()) {
            return readBalance(connection, 1);
        }
    }

    public long writeSkewDemo() throws SQLException {
        try (Connection first = dataSource.getConnection();
             Connection second = dataSource.getConnection()) {
            first.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            second.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            first.setAutoCommit(false);
            second.setAutoCommit(false);
            try {
                if (onCallCount(first) < 2) {
                    throw new IllegalStateException("expected at least two doctors on call");
                }
                if (onCallCount(second) < 2) {
                    throw new IllegalStateException("expected at least two doctors on call");
                }

                setOnCall(first, 1, false);
                setOnCall(second, 2, false);

                first.commit();
                second.commit();
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(first);
                rollbackQuietly(second);
                throw e;
            }
        }
        try (Connection connection = dataSource.getConnection()) {
            return onCallCount(connection);
        }
    }

    public List<String> savepointPartialRollback() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                insertNote(connection, "A");
                Savepoint savepoint = connection.setSavepoint("inner");
                insertNote(connection, "B");
                connection.rollback(savepoint);
                insertNote(connection, "C");
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(connection);
                throw e;
            }
        }
        return readNotes();
    }

    private List<String> readNotes() throws SQLException {
        List<String> values = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "select value from notes order by id");
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                values.add(resultSet.getString(1));
            }
        }
        return values;
    }

    private static void insertNote(Connection connection, String value) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "insert into notes(value) values (?)")) {
            statement.setString(1, value);
            statement.executeUpdate();
        }
    }

    private static long onCallCount(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "select count(*) from doctors where on_call");
             ResultSet resultSet = statement.executeQuery()) {
            resultSet.next();
            return resultSet.getLong(1);
        }
    }

    private static void setOnCall(Connection connection, long id, boolean onCall) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "update doctors set on_call = ? where id = ?")) {
            statement.setBoolean(1, onCall);
            statement.setLong(2, id);
            statement.executeUpdate();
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

    private static void writeBalance(Connection connection, long id, long balance) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "update accounts set balance = ? where id = ?")) {
            statement.setLong(1, balance);
            statement.setLong(2, id);
            statement.executeUpdate();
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
