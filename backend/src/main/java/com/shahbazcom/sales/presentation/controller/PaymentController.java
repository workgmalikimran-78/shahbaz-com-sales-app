package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.CreatePaymentCommand;
import com.shahbazcom.sales.application.service.PaymentAllocationCommand;
import com.shahbazcom.sales.application.service.PaymentApplicationService;
import com.shahbazcom.sales.domain.model.Payment;
import com.shahbazcom.sales.domain.model.enums.PaymentMethod;
import com.shahbazcom.sales.domain.model.enums.PaymentStatus;
import com.shahbazcom.sales.domain.model.enums.PrinterType;
import com.shahbazcom.sales.infrastructure.printing.EscPosReceiptFormatter;
import com.shahbazcom.sales.infrastructure.security.UserPrincipal;
import com.shahbazcom.sales.presentation.dto.payment.CreatePaymentRequest;
import com.shahbazcom.sales.presentation.dto.payment.PaymentEmailResponse;
import com.shahbazcom.sales.presentation.dto.payment.PaymentResponse;
import com.shahbazcom.sales.presentation.dto.payment.PaymentWhatsAppResponse;
import com.shahbazcom.sales.presentation.mapper.PaymentDtoMapper;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentApplicationService paymentApplicationService;

    public PaymentController(PaymentApplicationService paymentApplicationService) {
        this.paymentApplicationService = paymentApplicationService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PAYMENT:CREATE')")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse create(
            @Valid @RequestBody CreatePaymentRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        Payment payment = paymentApplicationService.createDraft(
                toCommand(request, principal.getUser().getId()));
        return toResponse(payment);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PAYMENT:UPDATE')")
    public PaymentResponse update(
            @PathVariable UUID id,
            @Valid @RequestBody CreatePaymentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        Payment payment = paymentApplicationService.updateDraft(
                id, toCommand(request, principal.getUser().getId()));
        return toResponse(payment);
    }

    @PostMapping("/{id}/post")
    @PreAuthorize("hasAuthority('PAYMENT:UPDATE')")
    public PaymentResponse post(@PathVariable UUID id) {
        return toResponse(paymentApplicationService.postPayment(id));
    }

    // Discarding a draft is editing it down to nothing, so it's gated the same as editing one
    // (PAYMENT:UPDATE) rather than PAYMENT:DELETE, which stays reserved for permanently removing
    // already-posted records elsewhere - a posted Payment can never be deleted via this endpoint.
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('PAYMENT:UPDATE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        paymentApplicationService.deleteDraft(id);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PAYMENT:READ')")
    public PaymentResponse getById(@PathVariable UUID id) {
        return toResponse(paymentApplicationService.getById(id));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PAYMENT:READ')")
    public Page<PaymentResponse> list(
            @RequestParam(required = false) UUID customerId,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(required = false) UUID receivedByUserId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) String paymentNumberPrefix,
            Pageable pageable) {
        return paymentApplicationService
                .list(customerId, paymentMethod, status, receivedByUserId, from, to, paymentNumberPrefix, pageable)
                .map(this::toResponse);
    }

    @GetMapping("/{id}/pdf")
    @PreAuthorize("hasAuthority('PAYMENT:READ')")
    public ResponseEntity<byte[]> getPdf(@PathVariable UUID id) {
        byte[] pdf = paymentApplicationService.generatePdf(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"payment-" + id + ".pdf\"")
                .body(pdf);
    }

    /**
     * Returns raw ESC/POS bytes for a thermal receipt printer - same client-prints-it-itself
     * contract as the equivalent invoice endpoint (see InvoiceController.getReceipt).
     */
    @GetMapping("/{id}/receipt")
    @PreAuthorize("hasAuthority('PAYMENT:READ')")
    public ResponseEntity<byte[]> getReceipt(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "MM_58") EscPosReceiptFormatter.PaperWidth width,
            @RequestParam(defaultValue = "ESC_POS_BT") PrinterType printerType) {
        byte[] receipt = paymentApplicationService.generateReceipt(id, width, printerType);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM).body(receipt);
    }

    /**
     * Manually (re-)sends the payment receipt PDF by email - see
     * PaymentApplicationService.sendEmail for exactly what this does and doesn't log. Always
     * returns 200 even if neither send succeeded; the response body says which addresses were
     * attempted and whether each succeeded.
     */
    @PostMapping("/{id}/send-email")
    @PreAuthorize("hasAuthority('PAYMENT:READ')")
    public PaymentEmailResponse sendEmail(@PathVariable UUID id) {
        return paymentApplicationService.sendEmail(id);
    }

    /**
     * Manually (re-)sends the payment receipt PDF to the customer's WhatsApp number on file - see
     * PaymentApplicationService.sendWhatsApp for exactly what this does and doesn't log.
     */
    @PostMapping("/{id}/send-whatsapp")
    @PreAuthorize("hasAuthority('PAYMENT:READ')")
    public PaymentWhatsAppResponse sendWhatsApp(@PathVariable UUID id) {
        return paymentApplicationService.sendWhatsApp(id);
    }

    private CreatePaymentCommand toCommand(CreatePaymentRequest request, UUID principalUserId) {
        List<PaymentAllocationCommand> allocations = request.allocations() == null
                ? List.of()
                : request.allocations().stream()
                        .map(a -> new PaymentAllocationCommand(
                                a.invoiceId(),
                                a.amount(),
                                a.instrumentType(),
                                a.chequeNumber(),
                                a.bankName(),
                                a.clearingDate()))
                        .toList();
        return new CreatePaymentCommand(
                request.customerId(),
                request.amount(),
                request.paymentMethod(),
                principalUserId,
                request.idempotencyKey(),
                request.notes(),
                request.discountAmount(),
                request.relatedPaymentId(),
                request.receivedAt(),
                allocations);
    }

    private PaymentResponse toResponse(Payment payment) {
        return PaymentDtoMapper.toResponse(payment, paymentApplicationService.getAllocations(payment.getId()));
    }
}
