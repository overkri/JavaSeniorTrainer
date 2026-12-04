package dev.seniortrainer.springlab.tx;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckedExceptionService {

    private final AccountRepository accounts;

    public CheckedExceptionService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Transactional(rollbackFor = Exception.class)
    public void insertThenThrowChecked() throws Exception {
        accounts.insert("checked");
        throw new Exception("checked failure");
    }
}
