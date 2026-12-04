package dev.seniortrainer.springlab.tx;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Упражнение m10.ex2: правила отката.
 *
 * <p>По умолчанию Spring откатывает транзакцию только на
 * {@link RuntimeException} и {@link Error}. Проверяемое исключение приводит к
 * коммиту. Сделайте так, чтобы строка не сохранялась. Аннотацию можно менять.</p>
 */
@Service
public class CheckedExceptionService {

    private final AccountRepository accounts;

    public CheckedExceptionService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Transactional
    public void insertThenThrowChecked() throws Exception {
        accounts.insert("checked");
        throw new Exception("checked failure");
    }
}
