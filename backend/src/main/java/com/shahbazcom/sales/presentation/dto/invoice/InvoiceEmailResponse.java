package com.shahbazcom.sales.presentation.dto.invoice;

public record InvoiceEmailResponse(
        String customerEmail,
        boolean customerEmailSent,
        String customerEmailError,
        String adminEmail,
        boolean adminEmailSent,
        String adminEmailError) {}
