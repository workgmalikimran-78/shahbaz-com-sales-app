package com.shahbazcom.sales.domain.service;

public record DeliveryResult(boolean success, String providerMessageId, String errorMessage) {

    public static DeliveryResult success(String providerMessageId) {
        return new DeliveryResult(true, providerMessageId, null);
    }

    public static DeliveryResult failure(String errorMessage) {
        return new DeliveryResult(false, null, errorMessage);
    }
}
