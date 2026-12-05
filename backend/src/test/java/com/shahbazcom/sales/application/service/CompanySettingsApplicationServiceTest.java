package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.repository.CompanySettingsRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CompanySettingsApplicationServiceTest {

    @Mock private CompanySettingsRepository companySettingsRepository;

    private CompanySettingsApplicationService service;

    @BeforeEach
    void setUp() {
        service = new CompanySettingsApplicationService(companySettingsRepository);
    }

    @Test
    void getReturnsTheSingleSeededRow() {
        CompanySettings settings = new CompanySettings();
        settings.setCompanyName("Zeeshan Industry");
        when(companySettingsRepository.findFirstByOrderByCreatedAtAsc()).thenReturn(Optional.of(settings));

        CompanySettings result = service.get();

        assertThat(result.getCompanyName()).isEqualTo("Zeeshan Industry");
    }

    @Test
    void getThrowsWhenNoRowExists() {
        when(companySettingsRepository.findFirstByOrderByCreatedAtAsc()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get()).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateOverwritesAllFieldsOnTheExistingRowRatherThanCreatingANewOne() {
        CompanySettings existing = new CompanySettings();
        existing.setCompanyName("Old Name");
        when(companySettingsRepository.findFirstByOrderByCreatedAtAsc()).thenReturn(Optional.of(existing));
        when(companySettingsRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        CompanySettings result = service.update(
                "New Name",
                "New Head Office Address",
                "New Factory Address",
                "TAX-1",
                "PKR",
                "ZI-INV",
                "data:image/png;base64,abc123",
                "admin@zeeshanindustry.example");

        assertThat(result).isSameAs(existing);
        assertThat(result.getCompanyName()).isEqualTo("New Name");
        assertThat(result.getHeadOfficeAddress()).isEqualTo("New Head Office Address");
        assertThat(result.getFactoryAddress()).isEqualTo("New Factory Address");
        assertThat(result.getTaxRegistrationNo()).isEqualTo("TAX-1");
        assertThat(result.getDefaultCurrency()).isEqualTo("PKR");
        assertThat(result.getInvoicePrefix()).isEqualTo("ZI-INV");
        assertThat(result.getLogoDataUri()).isEqualTo("data:image/png;base64,abc123");
        assertThat(result.getAdminNotificationEmail()).isEqualTo("admin@zeeshanindustry.example");
    }
}
