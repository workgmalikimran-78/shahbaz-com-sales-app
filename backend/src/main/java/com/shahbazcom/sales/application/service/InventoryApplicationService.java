package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.exception.InsufficientStockException;
import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.Inventory;
import com.shahbazcom.sales.domain.model.Product;
import com.shahbazcom.sales.domain.model.StockMovement;
import com.shahbazcom.sales.domain.model.Warehouse;
import com.shahbazcom.sales.domain.model.enums.StockMovementType;
import com.shahbazcom.sales.domain.repository.InventoryRepository;
import com.shahbazcom.sales.domain.repository.ProductRepository;
import com.shahbazcom.sales.domain.repository.StockMovementRepository;
import com.shahbazcom.sales.domain.repository.WarehouseRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stock adjustment is the only Phase 2 writer of inventory/stock_movements. Sale-driven
 * decrements (module 4's "automatically decrease stock when a sale is posted") are Phase 5's
 * responsibility and will reuse this same movement_type/reference_type/reference_id pattern
 * with movement_type=SALE instead of ADJUSTMENT.
 */
@Service
public class InventoryApplicationService {

    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository stockMovementRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final AuditorAware<UUID> auditorAware;

    public InventoryApplicationService(
            InventoryRepository inventoryRepository,
            StockMovementRepository stockMovementRepository,
            ProductRepository productRepository,
            WarehouseRepository warehouseRepository,
            AuditorAware<UUID> auditorAware) {
        this.inventoryRepository = inventoryRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.auditorAware = auditorAware;
    }

    @Transactional
    public Inventory adjustStock(
            UUID productId, UUID warehouseId, BigDecimal delta, String notes, boolean allowNegative) {
        Product product = productRepository
                .findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("product", productId));
        Warehouse warehouse = warehouseRepository
                .findById(warehouseId)
                .orElseThrow(() -> new ResourceNotFoundException("warehouse", warehouseId));

        Inventory inventory = inventoryRepository
                .findByProductIdAndWarehouseId(productId, warehouseId)
                .orElseGet(() -> {
                    Inventory created = new Inventory();
                    created.setProduct(product);
                    created.setWarehouse(warehouse);
                    created.setQuantityOnHand(BigDecimal.ZERO);
                    return created;
                });

        BigDecimal newQuantity = inventory.getQuantityOnHand().add(delta);
        if (newQuantity.signum() < 0 && !allowNegative) {
            throw new InsufficientStockException(inventory.getQuantityOnHand(), delta.negate());
        }

        inventory.setQuantityOnHand(newQuantity);
        Inventory saved = inventoryRepository.save(inventory);

        StockMovement movement = new StockMovement();
        movement.setProduct(product);
        movement.setWarehouse(warehouse);
        movement.setMovementType(StockMovementType.ADJUSTMENT);
        movement.setQuantity(delta);
        movement.setReferenceType("MANUAL_ADJUSTMENT");
        movement.setNotes(notes);
        movement.setCreatedBy(auditorAware.getCurrentAuditor().orElse(null));
        stockMovementRepository.save(movement);

        return saved;
    }

    public List<Inventory> getByProduct(UUID productId) {
        return inventoryRepository.findAllByProductId(productId);
    }

    public Page<Inventory> list(Pageable pageable) {
        return inventoryRepository.findAll(pageable);
    }

    public Page<StockMovement> movementHistory(UUID productId, UUID warehouseId, Pageable pageable) {
        return stockMovementRepository.findAllByProductIdAndWarehouseId(productId, warehouseId, pageable);
    }
}
