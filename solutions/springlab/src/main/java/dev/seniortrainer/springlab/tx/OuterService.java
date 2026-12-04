package dev.seniortrainer.springlab.tx;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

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
        // Вызов через прокси другого бина: REQUIRES_NEW срабатывает.
        inner.insertRequiresNew("inner");
        throw new IllegalStateException("outer fails");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void insertRequiresNew(String owner) {
        accounts.insert(owner);
    }
}
