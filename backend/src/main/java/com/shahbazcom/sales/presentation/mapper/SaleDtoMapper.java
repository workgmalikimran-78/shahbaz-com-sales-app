package com.shahbazcom.sales.presentation.mapper;

import com.shahbazcom.sales.domain.model.Sale;
import com.shahbazcom.sales.domain.model.SaleItem;
import com.shahbazcom.sales.presentation.dto.sales.SaleItemResponse;
import com.shahbazcom.sales.presentation.dto.sales.SaleResponse;

public final class SaleDtoMapper {

    private SaleDtoMapper() {}

    public static SaleResponse toResponse(Sale sale) {
        return new SaleResponse(
                sale.getId(),
                sale.getSaleNumber(),
                sale.getCustomer().getId(),
                sale.getCustomer().getName(),
                sale.getSalesman().getId(),
                sale.getSalesman().getFullName(),
                sale.getStatus().name(),
                sale.getSubtotal(),
                sale.getDiscountTotal(),
                sale.getTaxTotal(),
                sale.getGrandTotal(),
                sale.getVehicleNo(),
                sale.getReferenceNo(),
                sale.getCartageAmount(),
                sale.getComments(),
                sale.getItems().stream().map(SaleDtoMapper::toItemResponse).toList(),
                sale.getPostedAt());
    }

    private static SaleItemResponse toItemResponse(SaleItem item) {
        return new SaleItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProduct().getName(),
                item.getProduct().getSku(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getDiscountAmount(),
                item.getTaxAmount(),
                item.getLineTotal());
    }
}
