package dev.seniortrainer.springlab.tx;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InnerService {

    private final AccountRepository accounts;

    public InnerService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void insertRequiresNew(String owner) {
        accounts.insert(owner);
    }

    @Transactional(propagation = Propagation.NESTED)
    public void insertNestedThenThrow(String owner) {
        accounts.insert(owner);
        throw new IllegalStateException("inner fails");
    }
}
