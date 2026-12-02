package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.ProductCategoryApplicationService;
import com.shahbazcom.sales.domain.model.ProductCategory;
import com.shahbazcom.sales.presentation.dto.product.CreateProductCategoryRequest;
import com.shahbazcom.sales.presentation.dto.product.ProductCategoryResponse;
import com.shahbazcom.sales.presentation.mapper.ProductDtoMapper;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/product-categories")
public class ProductCategoryController {

    private final ProductCategoryApplicationService productCategoryApplicationService;

    public ProductCategoryController(ProductCategoryApplicationService productCategoryApplicationService) {
        this.productCategoryApplicationService = productCategoryApplicationService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PRODUCT:CREATE')")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductCategoryResponse create(@Valid @RequestBody CreateProductCategoryRequest request) {
        ProductCategory category =
                productCategoryApplicationService.create(request.name(), request.parentCategoryId());
        return ProductDtoMapper.toResponse(category);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PRODUCT:UPDATE')")
    public ProductCategoryResponse update(
            @PathVariable UUID id, @Valid @RequestBody CreateProductCategoryRequest request) {
        ProductCategory category =
                productCategoryApplicationService.update(id, request.name(), request.parentCategoryId());
        return ProductDtoMapper.toResponse(category);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PRODUCT:READ')")
    public List<ProductCategoryResponse> listAll() {
        return productCategoryApplicationService.listAll().stream().map(ProductDtoMapper::toResponse).toList();
    }
}
