package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.Inventory;
import com.shahbazcom.sales.domain.repository.InventoryRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryJpaRepository extends JpaRepository<Inventory, UUID>, InventoryRepository {}
