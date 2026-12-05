package com.shahbazcom.sales.presentation.dto.settings;

import java.util.UUID;

public record CompanySettingsResponse(
        UUID id,
        String companyName,
        String headOfficeAddress,
        String factoryAddress,
        String taxRegistrationNo,
        String defaultCurrency,
        String invoicePrefix,
        String logoDataUri,
        String adminNotificationEmail) {}
