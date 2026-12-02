package com.shahbazcom.sales.infrastructure.persistence.jpa;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.AbstractQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

/**
 * Shared single-table paged-query plumbing (content query + separate count query + sort) for the
 * *RepositoryCustomImpl classes, so each one only has to supply its own WHERE-predicate logic.
 * Not suitable for the handful of queries that need a join/aggregate (e.g. Product's
 * in-stock/available-stock queries) - those build their own CriteriaQuery directly.
 */
final class JpaCriteriaPageSupport {

    private JpaCriteriaPageSupport() {}

    /** The enclosing query is passed through so a predicate can build a correlated subquery off it. */
    interface PredicateFactory<T> {
        List<Predicate> build(CriteriaBuilder cb, Root<T> root, AbstractQuery<?> query);
    }

    static <T> Page<T> findPage(
            EntityManager entityManager, Class<T> entityClass, Pageable pageable, PredicateFactory<T> predicateFactory) {

        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        CriteriaQuery<T> query = cb.createQuery(entityClass);
        Root<T> root = query.from(entityClass);
        query.where(predicateFactory.build(cb, root, query).toArray(new Predicate[0]));
        applySort(query, root, cb, pageable);

        List<T> content = entityManager
                .createQuery(query)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList();

        CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
        Root<T> countRoot = countQuery.from(entityClass);
        countQuery
                .select(cb.count(countRoot))
                .where(predicateFactory.build(cb, countRoot, countQuery).toArray(new Predicate[0]));
        long total = entityManager.createQuery(countQuery).getSingleResult();

        return new PageImpl<>(content, pageable, total);
    }

    private static <T> void applySort(CriteriaQuery<T> query, Root<T> root, CriteriaBuilder cb, Pageable pageable) {
        if (pageable.getSort().isUnsorted()) {
            return;
        }
        List<Order> orders = new ArrayList<>();
        pageable.getSort().forEach(order -> {
            Path<Object> path = root.get(order.getProperty());
            orders.add(order.isAscending() ? cb.asc(path) : cb.desc(path));
        });
        query.orderBy(orders);
    }
}
