package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.InvoiceApplicationService;
import com.shahbazcom.sales.domain.model.enums.InvoiceStatus;
import com.shahbazcom.sales.domain.model.enums.PrinterType;
import com.shahbazcom.sales.infrastructure.printing.EscPosReceiptFormatter;
import com.shahbazcom.sales.presentation.dto.invoice.InvoiceEmailResponse;
import com.shahbazcom.sales.presentation.dto.invoice.InvoiceResponse;
import com.shahbazcom.sales.presentation.dto.invoice.InvoiceWhatsAppResponse;
import com.shahbazcom.sales.presentation.mapper.InvoiceDtoMapper;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/invoices")
public class InvoiceController {

    private final InvoiceApplicationService invoiceApplicationService;

    public InvoiceController(InvoiceApplicationService invoiceApplicationService) {
        this.invoiceApplicationService = invoiceApplicationService;
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('INVOICE:READ')")
    public InvoiceResponse getById(@PathVariable UUID id) {
        return InvoiceDtoMapper.toResponse(invoiceApplicationService.getById(id));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('INVOICE:READ')")
    public Page<InvoiceResponse> list(
            @RequestParam(required = false) UUID customerId,
            @RequestParam(required = false) UUID salesmanId,
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(required = false) Boolean outstandingOnly,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) String invoiceNumberPrefix,
            Pageable pageable) {
        return invoiceApplicationService
                .list(customerId, salesmanId, status, outstandingOnly, from, to, invoiceNumberPrefix, pageable)
                .map(InvoiceDtoMapper::toResponse);
    }

    @GetMapping("/{id}/pdf")
    @PreAuthorize("hasAuthority('INVOICE:READ')")
    public ResponseEntity<byte[]> getPdf(@PathVariable UUID id) {
        byte[] pdf = invoiceApplicationService.generatePdf(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"invoice-" + id + ".pdf\"")
                .body(pdf);
    }

    /**
     * Returns raw ESC/POS bytes for a thermal receipt printer - the mobile/web client is
     * responsible for actually sending them to a printer (Bluetooth/USB/QZ Tray), which this
     * backend has no visibility into (see docs/IMPLEMENTATION_PLAN.md Phase 7).
     */
    @GetMapping("/{id}/receipt")
    @PreAuthorize("hasAuthority('INVOICE:READ')")
    public ResponseEntity<byte[]> getReceipt(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "MM_58") EscPosReceiptFormatter.PaperWidth width,
            @RequestParam(defaultValue = "ESC_POS_BT") PrinterType printerType) {
        byte[] receipt = invoiceApplicationService.generateReceipt(id, width, printerType);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM).body(receipt);
    }

    /**
     * Manually (re-)sends the invoice PDF by email to the customer and/or the configured admin
     * notification address - see InvoiceApplicationService.sendEmail for exactly what this does
     * and doesn't log. Always returns 200 even if neither send succeeded; the response body says
     * which addresses were attempted and whether each succeeded.
     */
    @PostMapping("/{id}/send-email")
    @PreAuthorize("hasAuthority('INVOICE:READ')")
    public InvoiceEmailResponse sendEmail(@PathVariable UUID id) {
        return invoiceApplicationService.sendEmail(id);
    }

    /**
     * Manually (re-)sends the invoice PDF to the customer's WhatsApp number on file - see
     * InvoiceApplicationService.sendWhatsApp for exactly what this does and doesn't log. Always
     * returns 200 even if the send failed; the response body says whether it succeeded.
     */
    @PostMapping("/{id}/send-whatsapp")
    @PreAuthorize("hasAuthority('INVOICE:READ')")
    public InvoiceWhatsAppResponse sendWhatsApp(@PathVariable UUID id) {
        return invoiceApplicationService.sendWhatsApp(id);
    }
}
