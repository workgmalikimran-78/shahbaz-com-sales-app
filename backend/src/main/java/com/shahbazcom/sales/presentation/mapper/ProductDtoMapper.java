package com.shahbazcom.sales.presentation.mapper;

import com.shahbazcom.sales.domain.model.Product;
import com.shahbazcom.sales.domain.model.ProductCategory;
import com.shahbazcom.sales.presentation.dto.product.ProductCategoryResponse;
import com.shahbazcom.sales.presentation.dto.product.ProductResponse;

public final class ProductDtoMapper {

    private ProductDtoMapper() {}

    public static ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getSku(),
                product.getBarcode(),
                product.getName(),
                product.getDescription(),
                product.getCategory() == null ? null : product.getCategory().getId(),
                product.getCategory() == null ? null : product.getCategory().getName(),
                product.getUom(),
                product.getPurchasePrice(),
                product.getSalePrice(),
                product.getTaxRatePercent(),
                product.getMinStockLevel(),
                product.getStatus().name());
    }

    public static ProductCategoryResponse toResponse(ProductCategory category) {
        return new ProductCategoryResponse(
                category.getId(),
                category.getName(),
                category.getParentCategory() == null ? null : category.getParentCategory().getId());
    }
}
