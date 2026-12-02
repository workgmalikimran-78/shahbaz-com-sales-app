package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.model.PrintLog;
import com.shahbazcom.sales.domain.model.enums.InvoiceStatus;
import com.shahbazcom.sales.domain.model.enums.PrinterType;
import com.shahbazcom.sales.domain.repository.CompanySettingsRepository;
import com.shahbazcom.sales.domain.repository.InvoiceRepository;
import com.shahbazcom.sales.domain.repository.InvoiceRepositoryCustom;
import com.shahbazcom.sales.domain.repository.InvoiceSearchCriteria;
import com.shahbazcom.sales.domain.repository.PrintLogRepository;
import com.shahbazcom.sales.domain.service.DeliveryResult;
import com.shahbazcom.sales.domain.service.EmailSender;
import com.shahbazcom.sales.domain.service.FileAttachment;
import com.shahbazcom.sales.domain.service.WhatsAppSender;
import com.shahbazcom.sales.infrastructure.pdf.InvoicePdfGenerator;
import com.shahbazcom.sales.infrastructure.printing.EscPosReceiptFormatter;
import com.shahbazcom.sales.presentation.dto.invoice.InvoiceEmailResponse;
import com.shahbazcom.sales.presentation.dto.invoice.InvoiceWhatsAppResponse;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class InvoiceApplicationService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceRepositoryCustom invoiceSearchRepository;
    private final CompanySettingsRepository companySettingsRepository;
    private final PrintLogRepository printLogRepository;
    private final InvoicePdfGenerator pdfGenerator;
    private final EscPosReceiptFormatter receiptFormatter;
    private final EmailSender emailSender;
    private final WhatsAppSender whatsAppSender;
    private final AuditorAware<UUID> auditorAware;

    public InvoiceApplicationService(
            InvoiceRepository invoiceRepository,
            InvoiceRepositoryCustom invoiceSearchRepository,
            CompanySettingsRepository companySettingsRepository,
            PrintLogRepository printLogRepository,
            InvoicePdfGenerator pdfGenerator,
            EscPosReceiptFormatter receiptFormatter,
            EmailSender emailSender,
            WhatsAppSender whatsAppSender,
            AuditorAware<UUID> auditorAware) {
        this.invoiceRepository = invoiceRepository;
        this.invoiceSearchRepository = invoiceSearchRepository;
        this.companySettingsRepository = companySettingsRepository;
        this.printLogRepository = printLogRepository;
        this.pdfGenerator = pdfGenerator;
        this.receiptFormatter = receiptFormatter;
        this.emailSender = emailSender;
        this.whatsAppSender = whatsAppSender;
        this.auditorAware = auditorAware;
    }

    public Invoice getById(UUID id) {
        return invoiceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("invoice", id));
    }

    public Page<Invoice> list(
            UUID customerId,
            UUID salesmanId,
            InvoiceStatus status,
            Boolean outstandingOnly,
            Instant from,
            Instant to,
            String invoiceNumberPrefix,
            Pageable pageable) {
        boolean noFilters = customerId == null
                && salesmanId == null
                && status == null
                && outstandingOnly == null
                && from == null
                && to == null
                && (invoiceNumberPrefix == null || invoiceNumberPrefix.isBlank());
        if (noFilters) {
            return invoiceRepository.findAll(pageable);
        }
        return invoiceSearchRepository.search(
                new InvoiceSearchCriteria(customerId, salesmanId, status, outstandingOnly, from, to, invoiceNumberPrefix),
                pageable);
    }

    public byte[] generatePdf(UUID invoiceId) {
        Invoice invoice = getById(invoiceId);
        CompanySettings settings = companySettings();
        return pdfGenerator.generate(invoice, settings);
    }

    public byte[] generateReceipt(UUID invoiceId, EscPosReceiptFormatter.PaperWidth width, PrinterType printerType) {
        Invoice invoice = getById(invoiceId);
        CompanySettings settings = companySettings();
        byte[] receipt = receiptFormatter.format(invoice, settings, width);

        PrintLog printLog = new PrintLog();
        printLog.setInvoice(invoice);
        printLog.setPrinterType(printerType);
        printLog.setPrintedBy(auditorAware.getCurrentAuditor().orElse(null));
        printLogRepository.save(printLog);

        return receipt;
    }

    /**
     * Manually (re-)sends the invoice PDF by email - to the customer's address on file, and to
     * the admin notification address configured on the Settings page, if either is set. This is
     * a separate, user-triggered action from the automatic INVOICE_POSTED outbox event (see
     * OutboxProcessingService) and deliberately doesn't write Notification/EmailDeliveryLog rows
     * the way that automatic path does - this is a convenience resend action, not the system's
     * official delivery record.
     */
    public InvoiceEmailResponse sendEmail(UUID invoiceId) {
        Invoice invoice = getById(invoiceId);
        CompanySettings settings = companySettings();
        String subject = "Invoice " + invoice.getInvoiceNumber();
        String body = "Dear " + invoice.getCustomer().getName() + ", please find attached invoice "
                + invoice.getInvoiceNumber() + " for " + invoice.getTotalAmount() + ". Thank you for your business.";
        FileAttachment attachment =
                new FileAttachment(invoice.getInvoiceNumber() + ".pdf", pdfGenerator.generate(invoice, settings), "application/pdf");

        String customerEmail = invoice.getCustomer().getEmail();
        boolean customerSent = false;
        String customerError = null;
        if (customerEmail != null && !customerEmail.isBlank()) {
            DeliveryResult result = emailSender.send(customerEmail, subject, body, attachment);
            customerSent = result.success();
            customerError = result.errorMessage();
        } else {
            customerError = "This customer has no email address on file.";
        }

        String adminEmail = settings.getAdminNotificationEmail();
        boolean adminSent = false;
        String adminError = null;
        if (adminEmail != null && !adminEmail.isBlank()) {
            DeliveryResult result = emailSender.send(adminEmail, subject, body, attachment);
            adminSent = result.success();
            adminError = result.errorMessage();
        } else {
            adminError = "No admin notification email is configured in Settings.";
        }

        return new InvoiceEmailResponse(customerEmail, customerSent, customerError, adminEmail, adminSent, adminError);
    }

    /**
     * Manually (re-)sends the invoice PDF to the customer's WhatsApp number on file, via the
     * WhatsApp Business Cloud API. Same convenience-resend semantics as {@link #sendEmail}: no
     * Notification/delivery-log rows are written here.
     */
    public InvoiceWhatsAppResponse sendWhatsApp(UUID invoiceId) {
        Invoice invoice = getById(invoiceId);
        String whatsappNumber = invoice.getCustomer().getWhatsappNumber();

        if (whatsappNumber == null || whatsappNumber.isBlank()) {
            return new InvoiceWhatsAppResponse(null, false, "This customer has no WhatsApp number on file.");
        }

        CompanySettings settings = companySettings();
        String body = "Dear " + invoice.getCustomer().getName() + ", please find attached invoice "
                + invoice.getInvoiceNumber() + " for " + invoice.getTotalAmount() + ". Thank you for your business.";
        FileAttachment attachment =
                new FileAttachment(invoice.getInvoiceNumber() + ".pdf", pdfGenerator.generate(invoice, settings), "application/pdf");

        DeliveryResult result = whatsAppSender.send(whatsappNumber, body, attachment);
        return new InvoiceWhatsAppResponse(whatsappNumber, result.success(), result.errorMessage());
    }

    private CompanySettings companySettings() {
        return companySettingsRepository
                .findFirstByOrderByCreatedAtAsc()
                .orElseThrow(() -> new IllegalStateException(
                        "No company_settings row exists - V12 migration should have seeded one."));
    }
}
