package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.ProductCategory;
import com.shahbazcom.sales.domain.repository.ProductCategoryRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductCategoryJpaRepository
        extends JpaRepository<ProductCategory, UUID>, ProductCategoryRepository {}
