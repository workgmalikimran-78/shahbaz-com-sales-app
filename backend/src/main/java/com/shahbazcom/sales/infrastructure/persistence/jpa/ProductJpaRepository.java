package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.Product;
import com.shahbazcom.sales.domain.repository.ProductRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductJpaRepository extends JpaRepository<Product, UUID>, ProductRepository {}
