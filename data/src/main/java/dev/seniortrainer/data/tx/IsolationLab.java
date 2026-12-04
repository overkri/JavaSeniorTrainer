package dev.seniortrainer.data.tx;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.List;

/**
 * Упражнение m08.ex1: уровни изоляции и аномалии чтения.
 *
 * <p>Таблица {@code accounts(id bigint primary key, balance bigint)}.
 * Обе задачи выполняются двумя соединениями и должны быть детерминированными:
 * сначала читает «читатель», затем пишет и коммитит «писатель», затем читатель
 * читает ещё раз.</p>
 *
 * <h2>1. Non-repeatable read</h2>
 * <p>{@link #readTwiceWithConcurrentUpdate(Isolation)} возвращает
 * {@code [первое чтение, второе чтение]} для строки {@code id = 1}. На
 * {@code READ_COMMITTED} значения должны отличаться, на
 * {@code REPEATABLE_READ} — совпадать.</p>
 *
 * <h2>2. Phantom read</h2>
 * <p>{@link #countRangeWithConcurrentInsert(Isolation)} дважды считает
 * {@code SELECT count(*) FROM accounts WHERE balance > 0}. Между чтениями
 * другое соединение вставляет новую строку и коммитит. В PostgreSQL
 * {@code REPEATABLE_READ} не пропускает фантомы, поэтому второй count не
 * меняется, а на {@code READ_COMMITTED} — растёт.</p>
 *
 * <p>Не забывайте: {@code setAutoCommit(false)}, {@code commit()},
 * {@code close()} и восстановление autocommit не должны теряться при
 * исключениях.</p>
 */
public final class IsolationLab {

    private final DataSource dataSource;

    public IsolationLab(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<Long> readTwiceWithConcurrentUpdate(Isolation isolation) throws SQLException {
        throw new UnsupportedOperationException("TODO m08.ex1: реализуйте non-repeatable read");
    }

    public List<Long> countRangeWithConcurrentInsert(Isolation isolation) throws SQLException {
        throw new UnsupportedOperationException("TODO m08.ex1: реализуйте phantom read");
    }
}
