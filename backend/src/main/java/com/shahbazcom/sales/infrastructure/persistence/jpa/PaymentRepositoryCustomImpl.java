package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.Payment;
import com.shahbazcom.sales.domain.repository.PaymentRepositoryCustom;
import com.shahbazcom.sales.domain.repository.PaymentSearchCriteria;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentRepositoryCustomImpl implements PaymentRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Page<Payment> search(PaymentSearchCriteria criteria, Pageable pageable) {
        return JpaCriteriaPageSupport.findPage(entityManager, Payment.class, pageable, (cb, root, query) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (criteria.customerId() != null) {
                predicates.add(cb.equal(root.get("customer").get("id"), criteria.customerId()));
            }
            if (criteria.paymentMethod() != null) {
                predicates.add(cb.equal(root.get("paymentMethod"), criteria.paymentMethod()));
            }
            if (criteria.status() != null) {
                predicates.add(cb.equal(root.get("status"), criteria.status()));
            }
            if (criteria.receivedByUserId() != null) {
                predicates.add(cb.equal(root.get("receivedBy").get("id"), criteria.receivedByUserId()));
            }
            if (criteria.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("receivedAt"), criteria.from()));
            }
            if (criteria.to() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("receivedAt"), criteria.to()));
            }
            if (criteria.paymentNumberPrefix() != null && !criteria.paymentNumberPrefix().isBlank()) {
                predicates.add(cb.like(
                        cb.lower(root.get("paymentNumber")),
                        criteria.paymentNumberPrefix().toLowerCase() + "%"));
            }
            return predicates;
        });
    }
}
