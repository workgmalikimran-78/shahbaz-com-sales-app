package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.Sale;
import com.shahbazcom.sales.domain.repository.SaleRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SaleJpaRepository extends JpaRepository<Sale, UUID>, SaleRepository {}
