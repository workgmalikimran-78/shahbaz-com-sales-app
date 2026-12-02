package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.Inventory;
import com.shahbazcom.sales.domain.model.Product;
import com.shahbazcom.sales.domain.repository.ProductRepositoryCustom;
import com.shahbazcom.sales.domain.repository.ProductSearchCriteria;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.AbstractQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
public class ProductRepositoryCustomImpl implements ProductRepositoryCustom {

    private static final String AVAILABLE_STOCK_SORT_PROPERTY = "availableStock";

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Page<Product> search(ProductSearchCriteria criteria, Pageable pageable) {
        Sort.Order stockSort = pageable.getSort().getOrderFor(AVAILABLE_STOCK_SORT_PROPERTY);
        if (stockSort != null) {
            return searchSortedByAvailableStock(criteria, pageable, stockSort);
        }
        return JpaCriteriaPageSupport.findPage(
                entityManager, Product.class, pageable, (cb, root, query) -> buildPredicates(criteria, cb, root, query));
    }

    private List<Predicate> buildPredicates(
            ProductSearchCriteria criteria, CriteriaBuilder cb, Root<Product> root, AbstractQuery<?> query) {
        List<Predicate> predicates = new ArrayList<>();
        if (criteria.search() != null && !criteria.search().isBlank()) {
            String pattern = "%" + criteria.search().toLowerCase() + "%";
            predicates.add(cb.or(
                    cb.like(cb.lower(root.get("name")), pattern),
                    cb.like(cb.lower(root.get("sku")), pattern),
                    cb.like(cb.lower(root.get("barcode")), pattern)));
        }
        if (criteria.categoryId() != null) {
            predicates.add(cb.equal(root.get("category").get("id"), criteria.categoryId()));
        }
        if (Boolean.TRUE.equals(criteria.inStockOnly())) {
            predicates.add(cb.exists(availableStockSubquery(cb, root, query)));
        }
        return predicates;
    }

    /**
     * Correlated EXISTS(inventory row for this product with positive available quantity in at
     * least one warehouse) - "in stock" doesn't need to sum across warehouses, just confirm at
     * least one has anything available.
     */
    private Subquery<Long> availableStockSubquery(CriteriaBuilder cb, Root<Product> productRoot, AbstractQuery<?> query) {
        Subquery<Long> subquery = query.subquery(Long.class);
        Root<Inventory> inventoryRoot = subquery.from(Inventory.class);
        subquery.select(cb.literal(1L));
        subquery.where(
                cb.equal(inventoryRoot.get("product"), productRoot),
                cb.greaterThan(
                        cb.diff(inventoryRoot.get("quantityOnHand"), inventoryRoot.get("reservedQuantity")),
                        BigDecimal.ZERO));
        return subquery;
    }

    /**
     * Sorting by available stock needs a per-product aggregate across warehouses (unlike the
     * plain in-stock-only filter, which only needs to know "any warehouse has some"), so this
     * runs its own CriteriaQuery with a correlated SUM(...) subquery as the ORDER BY expression
     * instead of going through JpaCriteriaPageSupport.
     */
    private Page<Product> searchSortedByAvailableStock(
            ProductSearchCriteria criteria, Pageable pageable, Sort.Order stockSort) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        CriteriaQuery<Product> query = cb.createQuery(Product.class);
        Root<Product> root = query.from(Product.class);
        query.where(buildPredicates(criteria, cb, root, query).toArray(new Predicate[0]));

        Subquery<BigDecimal> stockSum = query.subquery(BigDecimal.class);
        Root<Inventory> sumInventoryRoot = stockSum.from(Inventory.class);
        stockSum.select(cb.coalesce(
                cb.sum(cb.diff(sumInventoryRoot.get("quantityOnHand"), sumInventoryRoot.get("reservedQuantity"))),
                BigDecimal.ZERO));
        stockSum.where(cb.equal(sumInventoryRoot.get("product"), root));
        query.orderBy(stockSort.isAscending() ? cb.asc(stockSum) : cb.desc(stockSum));

        List<Product> content = entityManager
                .createQuery(query)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList();

        CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
        Root<Product> countRoot = countQuery.from(Product.class);
        countQuery
                .select(cb.count(countRoot))
                .where(buildPredicates(criteria, cb, countRoot, countQuery).toArray(new Predicate[0]));
        long total = entityManager.createQuery(countQuery).getSingleResult();

        return new PageImpl<>(content, pageable, total);
    }
}
