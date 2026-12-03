package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.repository.CompanySettingsRepository;
import com.shahbazcom.sales.domain.repository.InvoiceRepository;
import com.shahbazcom.sales.domain.repository.InvoiceRepositoryCustom;
import com.shahbazcom.sales.domain.repository.PrintLogRepository;
import com.shahbazcom.sales.domain.service.DeliveryResult;
import com.shahbazcom.sales.domain.service.EmailSender;
import com.shahbazcom.sales.domain.service.WhatsAppSender;
import com.shahbazcom.sales.infrastructure.pdf.InvoicePdfGenerator;
import com.shahbazcom.sales.infrastructure.printing.EscPosReceiptFormatter;
import com.shahbazcom.sales.presentation.dto.invoice.InvoiceEmailResponse;
import com.shahbazcom.sales.presentation.dto.invoice.InvoiceWhatsAppResponse;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.AuditorAware;

@ExtendWith(MockitoExtension.class)
class InvoiceApplicationServiceTest {

    @Mock private InvoiceRepository invoiceRepository;
    @Mock private InvoiceRepositoryCustom invoiceSearchRepository;
    @Mock private CompanySettingsRepository companySettingsRepository;
    @Mock private PrintLogRepository printLogRepository;
    @Mock private InvoicePdfGenerator pdfGenerator;
    @Mock private EscPosReceiptFormatter receiptFormatter;
    @Mock private EmailSender emailSender;
    @Mock private WhatsAppSender whatsAppSender;
    @Mock private AuditorAware<UUID> auditorAware;

    private InvoiceApplicationService service;

    @BeforeEach
    void setUp() {
        service = new InvoiceApplicationService(
                invoiceRepository,
                invoiceSearchRepository,
                companySettingsRepository,
                printLogRepository,
                pdfGenerator,
                receiptFormatter,
                emailSender,
                whatsAppSender,
                auditorAware);
    }

    private Invoice anInvoice(String customerEmail) {
        Customer customer = new Customer();
        customer.setName("Metro Chemical Traders");
        customer.setEmail(customerEmail);
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber("INV-000004");
        invoice.setCustomer(customer);
        invoice.setTotalAmount(new BigDecimal("2053.20"));
        return invoice;
    }

    private Invoice anInvoiceWithWhatsapp(String whatsappNumber) {
        Customer customer = new Customer();
        customer.setName("Metro Chemical Traders");
        customer.setWhatsappNumber(whatsappNumber);
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber("INV-000004");
        invoice.setCustomer(customer);
        invoice.setTotalAmount(new BigDecimal("2053.20"));
        return invoice;
    }

    @Test
    void sendsToBothCustomerAndConfiguredAdminAddressWhenBothArePresent() {
        Invoice invoice = anInvoice("customer@example.com");
        CompanySettings settings = new CompanySettings();
        settings.setAdminNotificationEmail("admin@zeeshanindustry.example");
        when(invoiceRepository.findById(any())).thenReturn(Optional.of(invoice));
        when(companySettingsRepository.findFirstByOrderByCreatedAtAsc()).thenReturn(Optional.of(settings));
        when(pdfGenerator.generate(any(), any())).thenReturn(new byte[] {1, 2, 3});
        when(emailSender.send(eq("customer@example.com"), any(), any(), any())).thenReturn(DeliveryResult.success(null));
        when(emailSender.send(eq("admin@zeeshanindustry.example"), any(), any(), any()))
                .thenReturn(DeliveryResult.success(null));

        InvoiceEmailResponse result = service.sendEmail(UUID.randomUUID());

        assertThat(result.customerEmail()).isEqualTo("customer@example.com");
        assertThat(result.customerEmailSent()).isTrue();
        assertThat(result.adminEmail()).isEqualTo("admin@zeeshanindustry.example");
        assertThat(result.adminEmailSent()).isTrue();
        verify(emailSender).send(eq("customer@example.com"), any(), any(), any());
        verify(emailSender).send(eq("admin@zeeshanindustry.example"), any(), any(), any());
    }

    @Test
    void reportsAClearReasonWhenTheCustomerHasNoEmailOnFile() {
        Invoice invoice = anInvoice(null);
        CompanySettings settings = new CompanySettings();
        when(invoiceRepository.findById(any())).thenReturn(Optional.of(invoice));
        when(companySettingsRepository.findFirstByOrderByCreatedAtAsc()).thenReturn(Optional.of(settings));
        when(pdfGenerator.generate(any(), any())).thenReturn(new byte[] {1, 2, 3});

        InvoiceEmailResponse result = service.sendEmail(UUID.randomUUID());

        assertThat(result.customerEmailSent()).isFalse();
        assertThat(result.customerEmailError()).contains("no email address on file");
        assertThat(result.adminEmailSent()).isFalse();
        assertThat(result.adminEmailError()).contains("No admin notification email is configured");
        verify(emailSender, never()).send(any(), any(), any(), any());
    }

    @Test
    void reportsTheProviderErrorWhenDeliveryFails() {
        Invoice invoice = anInvoice("customer@example.com");
        CompanySettings settings = new CompanySettings();
        when(invoiceRepository.findById(any())).thenReturn(Optional.of(invoice));
        when(companySettingsRepository.findFirstByOrderByCreatedAtAsc()).thenReturn(Optional.of(settings));
        when(pdfGenerator.generate(any(), any())).thenReturn(new byte[] {1, 2, 3});
        when(emailSender.send(eq("customer@example.com"), any(), any(), any()))
                .thenReturn(DeliveryResult.failure("SMTP not configured"));

        InvoiceEmailResponse result = service.sendEmail(UUID.randomUUID());

        assertThat(result.customerEmailSent()).isFalse();
        assertThat(result.customerEmailError()).isEqualTo("SMTP not configured");
    }

    @Test
    void sendsToTheCustomerWhatsappNumberWhenPresent() {
        Invoice invoice = anInvoiceWithWhatsapp("+923001234567");
        CompanySettings settings = new CompanySettings();
        when(invoiceRepository.findById(any())).thenReturn(Optional.of(invoice));
        when(companySettingsRepository.findFirstByOrderByCreatedAtAsc()).thenReturn(Optional.of(settings));
        when(pdfGenerator.generate(any(), any())).thenReturn(new byte[] {1, 2, 3});
        when(whatsAppSender.sendInvoiceNotification(eq("+923001234567"), any(), any(), any(), any()))
                .thenReturn(DeliveryResult.success(null));

        InvoiceWhatsAppResponse result = service.sendWhatsApp(UUID.randomUUID());

        assertThat(result.whatsappNumber()).isEqualTo("+923001234567");
        assertThat(result.whatsappSent()).isTrue();
        verify(whatsAppSender).sendInvoiceNotification(eq("+923001234567"), any(), any(), any(), any());
    }

    @Test
    void reportsAClearReasonWhenTheCustomerHasNoWhatsappNumberOnFile() {
        Invoice invoice = anInvoiceWithWhatsapp(null);
        when(invoiceRepository.findById(any())).thenReturn(Optional.of(invoice));

        InvoiceWhatsAppResponse result = service.sendWhatsApp(UUID.randomUUID());

        assertThat(result.whatsappSent()).isFalse();
        assertThat(result.whatsappError()).contains("no WhatsApp number on file");
        verify(whatsAppSender, never()).sendInvoiceNotification(any(), any(), any(), any(), any());
    }

    @Test
    void reportsTheProviderErrorWhenWhatsappDeliveryFails() {
        Invoice invoice = anInvoiceWithWhatsapp("+923001234567");
        CompanySettings settings = new CompanySettings();
        when(invoiceRepository.findById(any())).thenReturn(Optional.of(invoice));
        when(companySettingsRepository.findFirstByOrderByCreatedAtAsc()).thenReturn(Optional.of(settings));
        when(pdfGenerator.generate(any(), any())).thenReturn(new byte[] {1, 2, 3});
        when(whatsAppSender.sendInvoiceNotification(eq("+923001234567"), any(), any(), any(), any()))
                .thenReturn(DeliveryResult.failure("WhatsApp API not configured"));

        InvoiceWhatsAppResponse result = service.sendWhatsApp(UUID.randomUUID());

        assertThat(result.whatsappSent()).isFalse();
        assertThat(result.whatsappError()).isEqualTo("WhatsApp API not configured");
    }
}
