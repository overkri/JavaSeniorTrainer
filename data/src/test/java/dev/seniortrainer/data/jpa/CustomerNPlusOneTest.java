package dev.seniortrainer.data.jpa;

import dev.seniortrainer.data.DataLabApplication;
import dev.seniortrainer.data.PostgresTestConfig;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        classes = DataLabApplication.class,
        properties = {
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.jpa.properties.hibernate.generate_statistics=true",
                "spring.jpa.show-sql=false"
        })
@Import(PostgresTestConfig.class)
@Transactional
class CustomerNPlusOneTest {

    @Autowired
    private CustomerQueryService service;

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @BeforeEach
    void setUp() {
        entityManager.createNativeQuery("truncate table orders, customers restart identity cascade")
                .executeUpdate();

        for (long customerId = 1; customerId <= 10; customerId++) {
            Customer customer = new Customer(customerId, "Customer " + customerId);
            entityManager.persist(customer);
            for (long orderId = 1; orderId <= 3; orderId++) {
                Order order = new Order(customerId * 100 + orderId, BigDecimal.valueOf(orderId * 10L));
                customer.addOrder(order);
                entityManager.persist(order);
            }
        }

        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void findSummariesMustNotExecuteQueryPerCustomer() {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        List<CustomerSummary> summaries = service.findSummaries();

        assertThat(summaries).hasSize(10);
        assertThat(summaries).allSatisfy(summary -> {
            assertThat(summary.name()).startsWith("Customer ");
            assertThat(summary.orderCount()).isEqualTo(3L);
        });
        assertThat(statistics.getPrepareStatementCount())
                .as("N+1: на 10 клиентов должен быть один агрегатный запрос, а не 11")
                .isLessThanOrEqualTo(1L);
    }
}
