package com.shahbazcom.sales.presentation.mapper;

import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.presentation.dto.invoice.InvoiceResponse;

public final class InvoiceDtoMapper {

    private InvoiceDtoMapper() {}

    public static InvoiceResponse toResponse(Invoice invoice) {
        return new InvoiceResponse(
                invoice.getId(),
                invoice.getInvoiceNumber(),
                invoice.getSale().getId(),
                invoice.getSale().getSaleNumber(),
                invoice.getCustomer().getId(),
                invoice.getCustomer().getName(),
                invoice.getStatus().name(),
                invoice.getTotalAmount(),
                invoice.getAmountPaid(),
                invoice.balanceDue(),
                invoice.getDueDate());
    }
}
