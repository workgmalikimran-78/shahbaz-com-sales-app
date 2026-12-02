package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.CreatePaymentCommand;
import com.shahbazcom.sales.application.service.PaymentAllocationCommand;
import com.shahbazcom.sales.application.service.PaymentApplicationService;
import com.shahbazcom.sales.domain.model.Payment;
import com.shahbazcom.sales.domain.model.enums.PaymentMethod;
import com.shahbazcom.sales.domain.model.enums.PaymentStatus;
import com.shahbazcom.sales.infrastructure.security.UserPrincipal;
import com.shahbazcom.sales.presentation.dto.payment.CreatePaymentRequest;
import com.shahbazcom.sales.presentation.dto.payment.PaymentResponse;
import com.shahbazcom.sales.presentation.mapper.PaymentDtoMapper;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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
        List<PaymentAllocationCommand> allocations = request.allocations() == null
                ? List.of()
                : request.allocations().stream()
                        .map(a -> new PaymentAllocationCommand(a.invoiceId(), a.amount()))
                        .toList();
        Payment payment = paymentApplicationService.recordPayment(new CreatePaymentCommand(
                request.customerId(),
                request.amount(),
                request.paymentMethod(),
                principal.getUser().getId(),
                request.idempotencyKey(),
                request.notes(),
                allocations));
        return toResponse(payment);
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

    private PaymentResponse toResponse(Payment payment) {
        return PaymentDtoMapper.toResponse(payment, paymentApplicationService.getAllocations(payment.getId()));
    }
}
