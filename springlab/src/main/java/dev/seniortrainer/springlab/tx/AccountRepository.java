package dev.seniortrainer.springlab.tx;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class AccountRepository {

    private final JdbcTemplate jdbcTemplate;

    public AccountRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(String owner) {
        jdbcTemplate.update("insert into accounts(owner) values (?)", owner);
    }

    public List<String> owners() {
        return jdbcTemplate.queryForList("select owner from accounts order by id", String.class);
    }
}
