package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.InventoryApplicationService;
import com.shahbazcom.sales.presentation.dto.inventory.InventoryResponse;
import com.shahbazcom.sales.presentation.dto.inventory.StockAdjustmentRequest;
import com.shahbazcom.sales.presentation.dto.inventory.StockMovementResponse;
import com.shahbazcom.sales.presentation.mapper.InventoryDtoMapper;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    private final InventoryApplicationService inventoryApplicationService;

    public InventoryController(InventoryApplicationService inventoryApplicationService) {
        this.inventoryApplicationService = inventoryApplicationService;
    }

    @PostMapping("/adjustments")
    @PreAuthorize("hasAuthority('INVENTORY:UPDATE')")
    public InventoryResponse adjustStock(@Valid @RequestBody StockAdjustmentRequest request) {
        var inventory = inventoryApplicationService.adjustStock(
                request.productId(),
                request.warehouseId(),
                request.delta(),
                request.notes(),
                request.allowNegative());
        return InventoryDtoMapper.toResponse(inventory);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('INVENTORY:READ')")
    public Page<InventoryResponse> list(Pageable pageable) {
        return inventoryApplicationService.list(pageable).map(InventoryDtoMapper::toResponse);
    }

    @GetMapping("/by-product/{productId}")
    @PreAuthorize("hasAuthority('INVENTORY:READ')")
    public List<InventoryResponse> getByProduct(@PathVariable UUID productId) {
        return inventoryApplicationService.getByProduct(productId).stream()
                .map(InventoryDtoMapper::toResponse)
                .toList();
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAuthority('INVENTORY:READ')")
    public Page<StockMovementResponse> movementHistory(
            @RequestParam UUID productId, @RequestParam UUID warehouseId, Pageable pageable) {
        return inventoryApplicationService
                .movementHistory(productId, warehouseId, pageable)
                .map(InventoryDtoMapper::toResponse);
    }
}
