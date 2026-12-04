package dev.seniortrainer.data.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    @Query("""
            select new dev.seniortrainer.data.jpa.CustomerSummary(c.id, c.name, count(o.id))
            from Customer c
            left join c.orders o
            group by c.id, c.name
            order by c.id
            """)
    List<CustomerSummary> findSummaries();
}
