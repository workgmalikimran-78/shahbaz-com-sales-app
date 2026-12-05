package com.shahbazcom.sales.presentation.mapper;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.presentation.dto.settings.CompanySettingsResponse;

public final class CompanySettingsDtoMapper {

    private CompanySettingsDtoMapper() {}

    public static CompanySettingsResponse toResponse(CompanySettings settings) {
        return new CompanySettingsResponse(
                settings.getId(),
                settings.getCompanyName(),
                settings.getHeadOfficeAddress(),
                settings.getFactoryAddress(),
                settings.getTaxRegistrationNo(),
                settings.getDefaultCurrency(),
                settings.getInvoicePrefix(),
                settings.getLogoDataUri(),
                settings.getAdminNotificationEmail());
    }
}
