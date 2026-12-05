package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.CompanySettingsApplicationService;
import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.presentation.dto.settings.CompanySettingsResponse;
import com.shahbazcom.sales.presentation.dto.settings.UpdateCompanySettingsRequest;
import com.shahbazcom.sales.presentation.mapper.CompanySettingsDtoMapper;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/settings")
public class CompanySettingsController {

    private final CompanySettingsApplicationService companySettingsApplicationService;

    public CompanySettingsController(CompanySettingsApplicationService companySettingsApplicationService) {
        this.companySettingsApplicationService = companySettingsApplicationService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('SETTINGS:READ')")
    public CompanySettingsResponse get() {
        return CompanySettingsDtoMapper.toResponse(companySettingsApplicationService.get());
    }

    @PutMapping
    @PreAuthorize("hasAuthority('SETTINGS:UPDATE')")
    public CompanySettingsResponse update(@Valid @RequestBody UpdateCompanySettingsRequest request) {
        CompanySettings settings = companySettingsApplicationService.update(
                request.companyName(),
                request.headOfficeAddress(),
                request.factoryAddress(),
                request.taxRegistrationNo(),
                request.defaultCurrency(),
                request.invoicePrefix(),
                request.logoDataUri(),
                request.adminNotificationEmail());
        return CompanySettingsDtoMapper.toResponse(settings);
    }
}
