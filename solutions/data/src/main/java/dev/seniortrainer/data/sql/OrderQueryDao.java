package dev.seniortrainer.data.sql;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class OrderQueryDao {

    private static final String BASE_SELECT = """
            select id, created_at, customer
            from orders
            """;

    private final DataSource dataSource;

    public OrderQueryDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<OrderRow> firstPage(int limit) {
        requirePositive(limit);
        String sql = BASE_SELECT + " order by created_at, id limit ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            return readRows(statement);
        } catch (SQLException e) {
            throw new IllegalStateException("firstPage failed", e);
        }
    }

    public List<OrderRow> pageAfter(Instant createdAt, long id, int limit) {
        requirePositive(limit);
        String sql = BASE_SELECT
                + " where (created_at, id) > (?, ?)"
                + " order by created_at, id limit ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.from(createdAt));
            statement.setLong(2, id);
            statement.setInt(3, limit);
            return readRows(statement);
        } catch (SQLException e) {
            throw new IllegalStateException("pageAfter failed", e);
        }
    }

    private static List<OrderRow> readRows(PreparedStatement statement) throws SQLException {
        List<OrderRow> rows = new ArrayList<>();
        try (ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                rows.add(new OrderRow(
                        resultSet.getLong("id"),
                        resultSet.getTimestamp("created_at").toInstant(),
                        resultSet.getString("customer")));
            }
        }
        return rows;
    }

    private static void requirePositive(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be > 0");
        }
    }
}
