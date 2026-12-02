package com.shahbazcom.sales.presentation.dto.customer;

import java.util.UUID;

public record CustomerAddressResponse(
        UUID id,
        String addressType,
        String line1,
        String line2,
        String city,
        String state,
        String postalCode,
        String country,
        boolean defaultAddress) {}
