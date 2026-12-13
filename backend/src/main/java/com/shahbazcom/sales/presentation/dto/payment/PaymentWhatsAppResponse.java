package com.shahbazcom.sales.presentation.dto.payment;

public record PaymentWhatsAppResponse(String whatsappNumber, boolean whatsappSent, String whatsappError) {}
