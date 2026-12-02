package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.Sale;
import com.shahbazcom.sales.domain.model.enums.SaleStatus;
import com.shahbazcom.sales.domain.repository.SaleRepositoryCustom;
import com.shahbazcom.sales.domain.repository.SaleSearchCriteria;
import com.shahbazcom.sales.domain.repository.SalesSummary;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public class SaleRepositoryCustomImpl implements SaleRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Page<Sale> search(SaleSearchCriteria criteria, Pageable pageable) {
        return JpaCriteriaPageSupport.findPage(entityManager, Sale.class, pageable, (cb, root, query) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (criteria.salesmanId() != null) {
                predicates.add(cb.equal(root.get("salesman").get("id"), criteria.salesmanId()));
            }
            if (criteria.status() != null) {
                predicates.add(cb.equal(root.get("status"), criteria.status()));
            }
            if (criteria.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), criteria.from()));
            }
            if (criteria.to() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), criteria.to()));
            }
            if (criteria.saleNumberPrefix() != null && !criteria.saleNumberPrefix().isBlank()) {
                predicates.add(
                        cb.like(cb.lower(root.get("saleNumber")), criteria.saleNumberPrefix().toLowerCase() + "%"));
            }
            return predicates;
        });
    }

    @Override
    public SalesSummary summarize(UUID salesmanId, Instant from, Instant to) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<Sale> root = query.from(Sale.class);

        List<Predicate> predicates = new ArrayList<>();
        predicates.add(cb.equal(root.get("status"), SaleStatus.POSTED));
        if (salesmanId != null) {
            predicates.add(cb.equal(root.get("salesman").get("id"), salesmanId));
        }
        if (from != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("postedAt"), from));
        }
        if (to != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("postedAt"), to));
        }
        query.where(predicates.toArray(new Predicate[0]));
        query.multiselect(cb.count(root), cb.coalesce(cb.sum(root.get("grandTotal")), BigDecimal.ZERO));

        Object[] result = entityManager.createQuery(query).getSingleResult();
        return new SalesSummary((Long) result[0], (BigDecimal) result[1]);
    }
}
