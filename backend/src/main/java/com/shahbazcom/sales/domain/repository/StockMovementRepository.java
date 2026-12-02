package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.StockMovement;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface StockMovementRepository {

    StockMovement save(StockMovement stockMovement);

    Page<StockMovement> findAllByProductIdAndWarehouseId(UUID productId, UUID warehouseId, Pageable pageable);
}
