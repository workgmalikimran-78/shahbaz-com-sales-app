package com.shahbazcom.sales.presentation.dto.customer;

import jakarta.validation.constraints.NotBlank;

public record CreateCustomerAddressRequest(
        String addressType,
        @NotBlank String line1,
        String line2,
        String city,
        String state,
        String postalCode,
        String country,
        boolean defaultAddress) {}
