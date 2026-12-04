package dev.seniortrainer.data.sql;

import dev.seniortrainer.data.PostgresFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OrderQueryDaoTest {

    private static final Instant BASE = Instant.parse("2026-01-01T00:00:00Z");

    private OrderQueryDao dao;

    @BeforeEach
    void setUp() throws SQLException {
        try (Connection connection = PostgresFixture.dataSource().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("drop table if exists orders");
            statement.execute("""
                    create table orders (
                        id bigserial primary key,
                        created_at timestamptz not null,
                        customer text not null
                    )
                    """);
            statement.execute("create index idx_orders_created_id on orders (created_at, id)");
        }

        try (Connection connection = PostgresFixture.dataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "insert into orders(created_at, customer) values (?, ?)")) {
            for (int i = 0; i < 25; i++) {
                statement.setTimestamp(1, Timestamp.from(BASE.plusSeconds(i / 3)));
                statement.setString(2, "customer-" + i);
                statement.addBatch();
            }
            statement.executeBatch();
        }

        dao = new OrderQueryDao(PostgresFixture.dataSource());
    }

    @Test
    void firstPageReturnsRowsInStableOrder() {
        List<OrderRow> page = dao.firstPage(5);

        assertThat(page).hasSize(5);
        assertThat(page).extracting(OrderRow::id).containsExactly(1L, 2L, 3L, 4L, 5L);
        assertThat(page.getFirst().createdAt()).isEqualTo(BASE);
    }

    @Test
    void pagesThroughTimestampTiesWithoutDuplicatesOrGaps() {
        List<OrderRow> page = dao.firstPage(4);
        List<Long> ids = new ArrayList<>();

        while (!page.isEmpty()) {
            ids.addAll(page.stream().map(OrderRow::id).toList());
            OrderRow last = page.getLast();
            page = dao.pageAfter(last.createdAt(), last.id(), 4);
        }

        assertThat(ids)
                .hasSize(25)
                .doesNotHaveDuplicates()
                .isSorted();
    }

    @Test
    void pageAfterLastRowReturnsEmptyList() {
        OrderRow last = dao.firstPage(100).getLast();

        assertThat(dao.pageAfter(last.createdAt(), last.id(), 10)).isEmpty();
    }
}
