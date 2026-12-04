package dev.seniortrainer.data.sql;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.List;

/**
 * Упражнение m07.ex1: keyset-пагинация.
 *
 * <p>Таблица {@code orders(id, created_at, customer)} отсортирована по
 * {@code (created_at, id)}. Нужно реализовать две страницы:</p>
 * <ul>
 *   <li>{@link #firstPage(int)} — первые {@code limit} строк;</li>
 *   <li>{@link #pageAfter(Instant, long, int)} — следующие строки строго после
 *       курсора {@code (createdAt, id)}.</li>
 * </ul>
 *
 * <p>Классическая ошибка — сравнивать только {@code created_at > ?}. Тогда
 * строки с тем же timestamp, что и последняя на предыдущей странице, теряются
 * или дублируются. Используйте row-value сравнение
 * {@code (created_at, id) > (?, ?)} и не забудьте про {@code ORDER BY}.</p>
 */
public final class OrderQueryDao {

    private final DataSource dataSource;

    public OrderQueryDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<OrderRow> firstPage(int limit) {
        throw new UnsupportedOperationException("TODO m07.ex1: реализуйте firstPage");
    }

    public List<OrderRow> pageAfter(Instant createdAt, long id, int limit) {
        throw new UnsupportedOperationException("TODO m07.ex1: реализуйте keyset-пагинацию");
    }
}
