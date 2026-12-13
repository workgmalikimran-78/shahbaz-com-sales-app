package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.PaymentAllocation;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface PaymentAllocationRepository {

    PaymentAllocation save(PaymentAllocation allocation);

    List<PaymentAllocation> findAllByInvoiceId(UUID invoiceId);

    List<PaymentAllocation> findAllByPaymentId(UUID paymentId);

    /** Sum of allocated_amount already recorded against this invoice (zero if none). */
    BigDecimal sumAllocatedByInvoiceId(UUID invoiceId);

    /** Removes every allocation on a payment - used to replace a DRAFT payment's lines wholesale on edit/delete. */
    void deleteAllByPaymentId(UUID paymentId);
}
