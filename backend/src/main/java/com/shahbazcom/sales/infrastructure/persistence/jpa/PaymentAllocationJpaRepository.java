package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.PaymentAllocation;
import com.shahbazcom.sales.domain.repository.PaymentAllocationRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentAllocationJpaRepository
        extends JpaRepository<PaymentAllocation, UUID>, PaymentAllocationRepository {

    @Override
    @Query(
            "SELECT COALESCE(SUM(a.allocatedAmount), 0) FROM PaymentAllocation a WHERE a.invoice.id = :invoiceId")
    BigDecimal sumAllocatedByInvoiceId(@Param("invoiceId") UUID invoiceId);
}
