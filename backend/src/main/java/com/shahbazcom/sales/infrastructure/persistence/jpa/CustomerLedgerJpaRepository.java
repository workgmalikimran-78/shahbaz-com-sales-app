package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.CustomerLedger;
import com.shahbazcom.sales.domain.repository.CustomerLedgerRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerLedgerJpaRepository
        extends JpaRepository<CustomerLedger, UUID>, CustomerLedgerRepository {}
