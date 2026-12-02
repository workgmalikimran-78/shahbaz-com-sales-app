package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.exception.DuplicateResourceException;
import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.ProductCategory;
import com.shahbazcom.sales.domain.repository.ProductCategoryRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductCategoryApplicationService {

    private final ProductCategoryRepository productCategoryRepository;

    public ProductCategoryApplicationService(ProductCategoryRepository productCategoryRepository) {
        this.productCategoryRepository = productCategoryRepository;
    }

    @Transactional
    public ProductCategory create(String name, UUID parentCategoryId) {
        if (productCategoryRepository.existsByName(name)) {
            throw new DuplicateResourceException("A product category named '" + name + "' already exists.");
        }
        ProductCategory category = new ProductCategory();
        category.setName(name);
        category.setParentCategory(resolveParent(parentCategoryId));
        return productCategoryRepository.save(category);
    }

    @Transactional
    public ProductCategory update(UUID id, String name, UUID parentCategoryId) {
        ProductCategory category = getById(id);
        if (!category.getName().equalsIgnoreCase(name) && productCategoryRepository.existsByName(name)) {
            throw new DuplicateResourceException("A product category named '" + name + "' already exists.");
        }
        category.setName(name);
        category.setParentCategory(resolveParent(parentCategoryId));
        return productCategoryRepository.save(category);
    }

    public ProductCategory getById(UUID id) {
        return productCategoryRepository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("product category", id));
    }

    public List<ProductCategory> listAll() {
        return productCategoryRepository.findAll();
    }

    private ProductCategory resolveParent(UUID parentCategoryId) {
        if (parentCategoryId == null) {
            return null;
        }
        return getById(parentCategoryId);
    }
}
