package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.repository.CompanySettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Single-row settings table (see CompanySettings) - V12 seeds exactly one row, so get() throwing
 * is an environment-setup problem (migrations not run) rather than a normal "not found" case.
 */
@Service
public class CompanySettingsApplicationService {

    private final CompanySettingsRepository companySettingsRepository;

    public CompanySettingsApplicationService(CompanySettingsRepository companySettingsRepository) {
        this.companySettingsRepository = companySettingsRepository;
    }

    public CompanySettings get() {
        return companySettingsRepository
                .findFirstByOrderByCreatedAtAsc()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No company_settings row exists - this should have been seeded by a migration."));
    }

    @Transactional
    public CompanySettings update(
            String companyName,
            String headOfficeAddress,
            String factoryAddress,
            String taxRegistrationNo,
            String defaultCurrency,
            String invoicePrefix,
            String logoDataUri,
            String adminNotificationEmail) {
        CompanySettings settings = get();
        settings.setCompanyName(companyName);
        settings.setHeadOfficeAddress(headOfficeAddress);
        settings.setFactoryAddress(factoryAddress);
        settings.setTaxRegistrationNo(taxRegistrationNo);
        settings.setDefaultCurrency(defaultCurrency);
        settings.setInvoicePrefix(invoicePrefix);
        settings.setLogoDataUri(logoDataUri);
        settings.setAdminNotificationEmail(adminNotificationEmail);
        return companySettingsRepository.save(settings);
    }
}
