package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.ProductCategory;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductCategoryRepository {

    ProductCategory save(ProductCategory category);

    Optional<ProductCategory> findById(UUID id);

    boolean existsByName(String name);

    List<ProductCategory> findAll();
}
