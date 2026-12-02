package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.exception.DuplicateResourceException;
import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.Product;
import com.shahbazcom.sales.domain.model.ProductCategory;
import com.shahbazcom.sales.domain.model.enums.ProductStatus;
import com.shahbazcom.sales.domain.repository.ProductCategoryRepository;
import com.shahbazcom.sales.domain.repository.ProductRepository;
import com.shahbazcom.sales.domain.repository.ProductRepositoryCustom;
import com.shahbazcom.sales.domain.repository.ProductSearchCriteria;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductApplicationService {

    private final ProductRepository productRepository;
    private final ProductRepositoryCustom productSearchRepository;
    private final ProductCategoryRepository productCategoryRepository;

    public ProductApplicationService(
            ProductRepository productRepository,
            ProductRepositoryCustom productSearchRepository,
            ProductCategoryRepository productCategoryRepository) {
        this.productRepository = productRepository;
        this.productSearchRepository = productSearchRepository;
        this.productCategoryRepository = productCategoryRepository;
    }

    @Transactional
    public Product create(CreateProductCommand command) {
        if (productRepository.existsBySku(command.sku())) {
            throw new DuplicateResourceException("A product with SKU '" + command.sku() + "' already exists.");
        }
        if (command.barcode() != null && productRepository.existsByBarcode(command.barcode())) {
            throw new DuplicateResourceException(
                    "A product with barcode '" + command.barcode() + "' already exists.");
        }

        Product product = new Product();
        product.setSku(command.sku());
        product.setBarcode(command.barcode());
        product.setName(command.name());
        product.setDescription(command.description());
        product.setCategory(resolveCategory(command.categoryId()));
        product.setUom(command.uom() == null ? "EACH" : command.uom());
        product.setPurchasePrice(nonNull(command.purchasePrice()));
        product.setSalePrice(nonNull(command.salePrice()));
        product.setTaxRatePercent(nonNull(command.taxRatePercent()));
        product.setMinStockLevel(nonNull(command.minStockLevel()));
        return productRepository.save(product);
    }

    @Transactional
    public Product update(UUID id, UpdateProductCommand command) {
        Product product = getById(id);
        product.setName(command.name());
        product.setDescription(command.description());
        product.setCategory(resolveCategory(command.categoryId()));
        product.setUom(command.uom() == null ? "EACH" : command.uom());
        product.setPurchasePrice(nonNull(command.purchasePrice()));
        product.setSalePrice(nonNull(command.salePrice()));
        product.setTaxRatePercent(nonNull(command.taxRatePercent()));
        product.setMinStockLevel(nonNull(command.minStockLevel()));
        return productRepository.save(product);
    }

    public Product getById(UUID id) {
        return productRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("product", id));
    }

    public Product getByBarcode(String barcode) {
        return productRepository
                .findByBarcode(barcode)
                .orElseThrow(() -> new ResourceNotFoundException("No product found with barcode " + barcode));
    }

    public Page<Product> list(String search, UUID categoryId, Boolean inStockOnly, Pageable pageable) {
        boolean noFilters = (search == null || search.isBlank()) && categoryId == null && inStockOnly == null;
        boolean plainSort = pageable.getSort().getOrderFor("availableStock") == null;
        if (noFilters && plainSort) {
            return productRepository.findAll(pageable);
        }
        return productSearchRepository.search(new ProductSearchCriteria(search, categoryId, inStockOnly), pageable);
    }

    @Transactional
    public Product discontinue(UUID id) {
        Product product = getById(id);
        product.setStatus(ProductStatus.DISCONTINUED);
        return productRepository.save(product);
    }

    @Transactional
    public Product reactivate(UUID id) {
        Product product = getById(id);
        product.setStatus(ProductStatus.ACTIVE);
        return productRepository.save(product);
    }

    private ProductCategory resolveCategory(UUID categoryId) {
        if (categoryId == null) {
            return null;
        }
        return productCategoryRepository
                .findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("product category", categoryId));
    }

    private BigDecimal nonNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
