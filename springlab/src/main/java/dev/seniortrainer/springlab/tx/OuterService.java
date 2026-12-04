package dev.seniortrainer.springlab.tx;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Упражнение m10.ex1: propagation и proxy.
 *
 * <p>Три сценария:</p>
 * <ol>
 *   <li>{@link #requiredWithRequiresNew()} — внешняя транзакция падает после
 *       вызова {@code REQUIRES_NEW}. Внутренняя строка должна остаться.</li>
 *   <li>{@link #requiredWithNested()} — внутренний {@code NESTED} падает, но
 *       внешний метод ловит исключение и коммитит. Должна остаться только
 *       внешняя строка.</li>
 *   <li>{@link #selfInvocationBug()} — вызов собственного
 *       {@code @Transactional(REQUIRES_NEW)} метода через {@code this}.
 *       Сейчас аннотация игнорируется, и внутренняя строка откатывается вместе
 *       с внешней. Почините поведение, не меняя публичную сигнатуру метода:
 *       вынесите вызов в отдельный бин, внедрите self-прокси или используйте
 *       {@code TransactionTemplate}.</li>
 * </ol>
 */
@Service
public class OuterService {

    private final AccountRepository accounts;
    private final InnerService inner;

    public OuterService(AccountRepository accounts, InnerService inner) {
        this.accounts = accounts;
        this.inner = inner;
    }

    @Transactional
    public void requiredWithRequiresNew() {
        accounts.insert("outer");
        inner.insertRequiresNew("inner");
        throw new IllegalStateException("outer fails");
    }

    @Transactional
    public void requiredWithNested() {
        accounts.insert("outer");
        try {
            inner.insertNestedThenThrow("inner");
        } catch (IllegalStateException expected) {
            // внешняя транзакция решает продолжить работу
        }
    }

    @Transactional
    public void selfInvocationBug() {
        accounts.insert("outer");
        this.insertRequiresNew("inner");
        throw new IllegalStateException("outer fails");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void insertRequiresNew(String owner) {
        accounts.insert(owner);
    }
}
