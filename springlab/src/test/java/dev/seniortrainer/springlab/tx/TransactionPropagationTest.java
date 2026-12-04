package dev.seniortrainer.springlab.tx;

import dev.seniortrainer.springlab.PostgresTestConfig;
import dev.seniortrainer.springlab.SpringLabApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = SpringLabApplication.class)
@Import(PostgresTestConfig.class)
class TransactionPropagationTest {

    @Autowired
    private OuterService outerService;

    @Autowired
    private CheckedExceptionService checkedExceptionService;

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("""
                create table if not exists accounts (
                    id bigserial primary key,
                    owner text not null
                )
                """);
        jdbcTemplate.execute("truncate table accounts restart identity");
    }

    @Test
    void requiresNewCommitsEvenWhenOuterTransactionRollsBack() {
        assertThatThrownBy(outerService::requiredWithRequiresNew)
                .isInstanceOf(IllegalStateException.class);

        assertThat(accounts.owners()).containsExactly("inner");
    }

    @Test
    void nestedRollsBackInnerPartButOuterCommits() {
        outerService.requiredWithNested();

        assertThat(accounts.owners()).containsExactly("outer");
    }

    @Test
    void selfInvocationMustNotSwallowRequiresNew() {
        assertThatThrownBy(outerService::selfInvocationBug)
                .isInstanceOf(IllegalStateException.class);

        assertThat(accounts.owners()).containsExactly("inner");
    }

    @Test
    void checkedExceptionRollsBackOnlyWithExplicitRule() {
        assertThatThrownBy(checkedExceptionService::insertThenThrowChecked)
                .isInstanceOf(Exception.class);

        assertThat(accounts.owners()).isEmpty();
    }
}
