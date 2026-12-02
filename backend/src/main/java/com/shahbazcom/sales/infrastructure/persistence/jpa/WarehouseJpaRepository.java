package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.Warehouse;
import com.shahbazcom.sales.domain.repository.WarehouseRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WarehouseJpaRepository extends JpaRepository<Warehouse, UUID>, WarehouseRepository {}
