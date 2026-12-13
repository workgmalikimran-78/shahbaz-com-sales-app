package com.shahbazcom.sales.presentation.mapper;

import com.shahbazcom.sales.domain.model.Payment;
import com.shahbazcom.sales.domain.model.PaymentAllocation;
import com.shahbazcom.sales.presentation.dto.payment.PaymentAllocationResponse;
import com.shahbazcom.sales.presentation.dto.payment.PaymentResponse;
import java.util.List;

public final class PaymentDtoMapper {

    private PaymentDtoMapper() {}

    public static PaymentResponse toResponse(Payment payment, List<PaymentAllocation> allocations) {
        return new PaymentResponse(
                payment.getId(),
                payment.getPaymentNumber(),
                payment.getCustomer().getId(),
                payment.getCustomer().getName(),
                payment.getAmount(),
                payment.getPaymentMethod().name(),
                payment.getStatus().name(),
                payment.getReceivedAt(),
                payment.getReceivedBy() == null ? null : payment.getReceivedBy().getId(),
                payment.getReceivedBy() == null ? null : payment.getReceivedBy().getFullName(),
                payment.getNotes(),
                payment.getDiscountAmount(),
                payment.getRelatedPayment() == null ? null : payment.getRelatedPayment().getId(),
                payment.getRelatedPayment() == null ? null : payment.getRelatedPayment().getPaymentNumber(),
                payment.getPostedAt(),
                allocations.stream().map(PaymentDtoMapper::toAllocationResponse).toList());
    }

    private static PaymentAllocationResponse toAllocationResponse(PaymentAllocation allocation) {
        return new PaymentAllocationResponse(
                allocation.getInvoice().getId(),
                allocation.getInvoice().getInvoiceNumber(),
                allocation.getAllocatedAmount(),
                allocation.getInstrumentType().name(),
                allocation.getChequeNumber(),
                allocation.getBankName(),
                allocation.getClearingDate());
    }
}
