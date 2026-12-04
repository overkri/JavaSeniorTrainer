package dev.seniortrainer.data.tx;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.util.List;

/**
 * Упражнение m08.ex2: потерянные обновления, write skew и savepoint.
 *
 * <p>Схема:</p>
 * <pre>
 * accounts(id bigint primary key, balance bigint)
 * doctors(id bigint primary key, on_call boolean)
 * notes(id bigserial primary key, value text)
 * </pre>
 *
 * <h2>Задачи</h2>
 * <ol>
 *   <li>{@link #incrementSafe(long)} — атомарно увеличить баланс на 1.
 *       Тест запускает 100 параллельных инкрементов и ожидает +100 к
 *       исходному балансу. Сравните с {@link #incrementUnsafe(long)}:
 *       read-modify-write теряет обновления.</li>
 *   <li>{@link #lostUpdateDemo()} — воспроизведите потерянное обновление
 *       двумя соединениями: оба читают 100, оба пишут 200, итог 200 вместо 300.
 *       Верните итоговый баланс.</li>
 *   <li>{@link #writeSkewDemo()} — воспроизведите write skew на дежурных
 *       врачах. Два врача на смене; каждая транзакция проверяет, что на смене
 *       хотя бы двое, и снимает с дежурства себя. На {@code REPEATABLE_READ}
 *       обе проверки проходят, итог — 0 дежурных. Верните это число.</li>
 *   <li>{@link #savepointPartialRollback()} — в одной транзакции вставьте
 *       {@code A}, поставьте savepoint, вставьте {@code B}, откатитесь к
 *       savepoint, вставьте {@code C} и закоммитьте. Верните значения,
 *       оставшиеся в {@code notes}: должно быть {@code [A, C]}.</li>
 * </ol>
 *
 * <p>Подсказка: для write skew порядок операций важен — оба соединения должны
 * прочитать счётчик до того, как любое из них сделает UPDATE.</p>
 */
public final class LockingLab {

    private final DataSource dataSource;

    public LockingLab(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Демонстрационный небезопасный пример: read-modify-write без блокировки.
     * Не используйте его в продакшене.
     */
    public void incrementUnsafe(long id) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            long balance = readBalance(connection, id);
            writeBalance(connection, id, balance + 1);
            connection.commit();
        }
    }

    public void incrementSafe(long id) throws SQLException {
        throw new UnsupportedOperationException("TODO m08.ex2: реализуйте атомарный инкремент");
    }

    public long lostUpdateDemo() throws SQLException {
        throw new UnsupportedOperationException("TODO m08.ex2: воспроизведите lost update");
    }

    public long writeSkewDemo() throws SQLException {
        throw new UnsupportedOperationException("TODO m08.ex2: воспроизведите write skew");
    }

    public List<String> savepointPartialRollback() throws SQLException {
        throw new UnsupportedOperationException("TODO m08.ex2: реализуйте частичный откат через savepoint");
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

    static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // упражнение: разберитесь, почему нельзя просто проглотить ошибку в проде
        }
    }

    static void closeQuietly(AutoCloseable closeable) {
        try {
            closeable.close();
        } catch (Exception ignored) {
            // см. rollbackQuietly
        }
    }
}
