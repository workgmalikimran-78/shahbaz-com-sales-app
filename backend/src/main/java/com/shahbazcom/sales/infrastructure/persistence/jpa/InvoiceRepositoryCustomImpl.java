package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.model.enums.InvoiceStatus;
import com.shahbazcom.sales.domain.repository.InvoiceRepositoryCustom;
import com.shahbazcom.sales.domain.repository.InvoiceSearchCriteria;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public class InvoiceRepositoryCustomImpl implements InvoiceRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Page<Invoice> search(InvoiceSearchCriteria criteria, Pageable pageable) {
        return JpaCriteriaPageSupport.findPage(entityManager, Invoice.class, pageable, (cb, root, query) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (criteria.customerId() != null) {
                predicates.add(cb.equal(root.get("customer").get("id"), criteria.customerId()));
            }
            if (criteria.salesmanId() != null) {
                predicates.add(cb.equal(root.get("sale").get("salesman").get("id"), criteria.salesmanId()));
            }
            if (criteria.status() != null) {
                predicates.add(cb.equal(root.get("status"), criteria.status()));
            }
            if (Boolean.TRUE.equals(criteria.outstandingOnly())) {
                predicates.add(root.get("status")
                        .in(InvoiceStatus.ISSUED, InvoiceStatus.PARTIALLY_PAID));
            }
            if (criteria.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), criteria.from()));
            }
            if (criteria.to() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), criteria.to()));
            }
            if (criteria.invoiceNumberPrefix() != null && !criteria.invoiceNumberPrefix().isBlank()) {
                predicates.add(cb.like(
                        cb.lower(root.get("invoiceNumber")),
                        criteria.invoiceNumberPrefix().toLowerCase() + "%"));
            }
            return predicates;
        });
    }
}
