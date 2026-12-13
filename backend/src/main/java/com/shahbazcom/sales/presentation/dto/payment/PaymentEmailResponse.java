package com.shahbazcom.sales.presentation.dto.payment;

public record PaymentEmailResponse(
        String customerEmail,
        boolean customerEmailSent,
        String customerEmailError,
        String adminEmail,
        boolean adminEmailSent,
        String adminEmailError) {}
