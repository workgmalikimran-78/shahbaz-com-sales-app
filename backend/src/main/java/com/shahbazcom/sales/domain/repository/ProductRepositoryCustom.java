package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ProductRepositoryCustom {

    Page<Product> search(ProductSearchCriteria criteria, Pageable pageable);
}
