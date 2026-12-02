package com.shahbazcom.sales.application.service;

public record CreateCustomerAddressCommand(
        String addressType,
        String line1,
        String line2,
        String city,
        String state,
        String postalCode,
        String country,
        boolean defaultAddress) {}
