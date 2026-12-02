package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.repository.CustomerRepositoryCustom;
import com.shahbazcom.sales.domain.repository.CustomerSearchCriteria;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public class CustomerRepositoryCustomImpl implements CustomerRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Page<Customer> search(CustomerSearchCriteria criteria, Pageable pageable) {
        return JpaCriteriaPageSupport.findPage(entityManager, Customer.class, pageable, (cb, root, query) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (criteria.search() != null && !criteria.search().isBlank()) {
                String pattern = "%" + criteria.search().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("customerCode")), pattern),
                        cb.like(cb.lower(root.get("mobile")), pattern)));
            }
            if (Boolean.TRUE.equals(criteria.hasOutstandingBalance())) {
                predicates.add(cb.greaterThan(root.get("outstandingBalance"), BigDecimal.ZERO));
            }
            return predicates;
        });
    }
}
