package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.Inventory;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface InventoryRepository {

    Inventory save(Inventory inventory);

    Optional<Inventory> findById(UUID id);

    Optional<Inventory> findByProductIdAndWarehouseId(UUID productId, UUID warehouseId);

    List<Inventory> findAllByProductId(UUID productId);

    Page<Inventory> findAll(Pageable pageable);
}
