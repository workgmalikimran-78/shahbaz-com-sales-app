package com.shahbazcom.sales.presentation.mapper;

import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.model.CustomerAddress;
import com.shahbazcom.sales.domain.model.CustomerLedger;
import com.shahbazcom.sales.presentation.dto.customer.CustomerAddressResponse;
import com.shahbazcom.sales.presentation.dto.customer.CustomerLedgerEntryResponse;
import com.shahbazcom.sales.presentation.dto.customer.CustomerResponse;

public final class CustomerDtoMapper {

    private CustomerDtoMapper() {}

    public static CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getCustomerCode(),
                customer.getName(),
                customer.getContactPerson(),
                customer.getMobile(),
                customer.getWhatsappNumber(),
                customer.getEmail(),
                customer.getTaxRegistrationNo(),
                customer.getOpeningBalance(),
                customer.getCreditLimit(),
                customer.getPaymentTermsDays(),
                customer.getAssignedSalesman() == null ? null : customer.getAssignedSalesman().getId(),
                customer.getAssignedSalesman() == null ? null : customer.getAssignedSalesman().getFullName(),
                customer.getOutstandingBalance(),
                customer.getStatus().name());
    }

    public static CustomerAddressResponse toResponse(CustomerAddress address) {
        return new CustomerAddressResponse(
                address.getId(),
                address.getAddressType(),
                address.getLine1(),
                address.getLine2(),
                address.getCity(),
                address.getState(),
                address.getPostalCode(),
                address.getCountry(),
                address.isDefaultAddress());
    }

    public static CustomerLedgerEntryResponse toResponse(CustomerLedger entry) {
        return new CustomerLedgerEntryResponse(
                entry.getId(),
                entry.getEntryType().name(),
                entry.getAmount(),
                entry.getRunningBalance(),
                entry.getReferenceType(),
                entry.getReferenceId(),
                entry.getDescription(),
                entry.getEntryDate());
    }
}
