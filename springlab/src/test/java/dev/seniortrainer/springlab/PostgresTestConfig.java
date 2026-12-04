package dev.seniortrainer.springlab;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import javax.sql.DataSource;

@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestConfig {

    @Bean
    DataSource dataSource() {
        return PostgresFixture.dataSource();
    }
}
