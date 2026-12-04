package dev.seniortrainer.data.jpa;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Упражнение m09.ex1: победите N+1.
 *
 * <p>Текущая реализация загружает всех клиентов, а затем для каждого отдельно
 * дергает ленивую коллекцию заказов. На 10 клиентах это 11 SQL-запросов.
 * Перепишите {@link #findSummaries()} так, чтобы получить агрегат одним
 * запросом (JPQL projection / {@code join ... group by}) или двумя, но без
 * запроса на каждого клиента.</p>
 *
 * <p>Тест включает Hibernate Statistics и проверяет
 * {@code prepareStatementCount <= 1} после прогрева. Не пытайтесь «спрятать»
 * запросы в кэш первого уровня: тест очищает persistence context.</p>
 */
@Service
public class CustomerQueryService {

    private final CustomerRepository customers;

    public CustomerQueryService(CustomerRepository customers) {
        this.customers = customers;
    }

    @Transactional(readOnly = true)
    public List<CustomerSummary> findSummaries() {
        return customers.findAll().stream()
                .map(customer -> new CustomerSummary(
                        customer.getId(),
                        customer.getName(),
                        customer.getOrders().size()))
                .toList();
    }
}
