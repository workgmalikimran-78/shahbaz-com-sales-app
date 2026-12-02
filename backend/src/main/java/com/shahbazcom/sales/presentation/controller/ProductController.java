package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.CreateProductCommand;
import com.shahbazcom.sales.application.service.ProductApplicationService;
import com.shahbazcom.sales.application.service.UpdateProductCommand;
import com.shahbazcom.sales.domain.model.Product;
import com.shahbazcom.sales.presentation.dto.product.CreateProductRequest;
import com.shahbazcom.sales.presentation.dto.product.ProductResponse;
import com.shahbazcom.sales.presentation.dto.product.UpdateProductRequest;
import com.shahbazcom.sales.presentation.mapper.ProductDtoMapper;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductApplicationService productApplicationService;

    public ProductController(ProductApplicationService productApplicationService) {
        this.productApplicationService = productApplicationService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PRODUCT:CREATE')")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(@Valid @RequestBody CreateProductRequest request) {
        Product product = productApplicationService.create(new CreateProductCommand(
                request.sku(),
                request.barcode(),
                request.name(),
                request.description(),
                request.categoryId(),
                request.uom(),
                request.purchasePrice(),
                request.salePrice(),
                request.taxRatePercent(),
                request.minStockLevel()));
        return ProductDtoMapper.toResponse(product);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PRODUCT:READ')")
    public ProductResponse getById(@PathVariable UUID id) {
        return ProductDtoMapper.toResponse(productApplicationService.getById(id));
    }

    @GetMapping("/barcode/{barcode}")
    @PreAuthorize("hasAuthority('PRODUCT:READ')")
    public ProductResponse getByBarcode(@PathVariable String barcode) {
        return ProductDtoMapper.toResponse(productApplicationService.getByBarcode(barcode));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PRODUCT:READ')")
    public Page<ProductResponse> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) Boolean inStockOnly,
            Pageable pageable) {
        return productApplicationService.list(search, categoryId, inStockOnly, pageable).map(ProductDtoMapper::toResponse);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PRODUCT:UPDATE')")
    public ProductResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateProductRequest request) {
        Product product = productApplicationService.update(
                id,
                new UpdateProductCommand(
                        request.name(),
                        request.description(),
                        request.categoryId(),
                        request.uom(),
                        request.purchasePrice(),
                        request.salePrice(),
                        request.taxRatePercent(),
                        request.minStockLevel()));
        return ProductDtoMapper.toResponse(product);
    }

    @PostMapping("/{id}/discontinue")
    @PreAuthorize("hasAuthority('PRODUCT:UPDATE')")
    public ProductResponse discontinue(@PathVariable UUID id) {
        return ProductDtoMapper.toResponse(productApplicationService.discontinue(id));
    }

    @PostMapping("/{id}/reactivate")
    @PreAuthorize("hasAuthority('PRODUCT:UPDATE')")
    public ProductResponse reactivate(@PathVariable UUID id) {
        return ProductDtoMapper.toResponse(productApplicationService.reactivate(id));
    }
}
