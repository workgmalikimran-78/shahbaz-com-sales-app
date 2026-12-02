package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.StockMovement;
import com.shahbazcom.sales.domain.repository.StockMovementRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockMovementJpaRepository
        extends JpaRepository<StockMovement, UUID>, StockMovementRepository {}
