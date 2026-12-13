package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.CreateSaleCommand;
import com.shahbazcom.sales.application.service.CreateSaleItemCommand;
import com.shahbazcom.sales.application.service.SalesApplicationService;
import com.shahbazcom.sales.domain.model.Sale;
import com.shahbazcom.sales.domain.model.enums.SaleStatus;
import com.shahbazcom.sales.domain.repository.SalesSummary;
import com.shahbazcom.sales.infrastructure.security.UserPrincipal;
import com.shahbazcom.sales.presentation.dto.sales.CreateSaleRequest;
import com.shahbazcom.sales.presentation.dto.sales.SaleResponse;
import com.shahbazcom.sales.presentation.dto.sales.SalesSummaryResponse;
import com.shahbazcom.sales.presentation.mapper.SaleDtoMapper;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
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

/**
 * The salesman identity on a sale is ALWAYS the authenticated caller, never a client-supplied
 * field - this is what lets Phase 6's offline sync preserve "the original salesman identity"
 * without trusting the client to say who they are.
 */
@RestController
@RequestMapping("/api/v1/sales")
public class SaleController {

    private final SalesApplicationService salesApplicationService;

    public SaleController(SalesApplicationService salesApplicationService) {
        this.salesApplicationService = salesApplicationService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SALES:CREATE')")
    @ResponseStatus(HttpStatus.CREATED)
    public SaleResponse create(
            @Valid @RequestBody CreateSaleRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        Sale sale = salesApplicationService.createDraft(toCommand(request, principal.getUser().getId()));
        return SaleDtoMapper.toResponse(sale);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('SALES:UPDATE')")
    public SaleResponse update(
            @PathVariable UUID id,
            @Valid @RequestBody CreateSaleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        Sale sale = salesApplicationService.updateDraft(id, toCommand(request, principal.getUser().getId()));
        return SaleDtoMapper.toResponse(sale);
    }

    // Discarding a draft is editing it down to nothing, so it's gated the same as editing one
    // (SALES:UPDATE) - a posted Sale can never be deleted via this endpoint.
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('SALES:UPDATE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        salesApplicationService.deleteDraft(id);
    }

    private CreateSaleCommand toCommand(CreateSaleRequest request, UUID principalUserId) {
        return new CreateSaleCommand(
                request.customerId(),
                principalUserId,
                request.items().stream()
                        .map(item -> new CreateSaleItemCommand(item.productId(), item.quantity(), item.discountAmount()))
                        .toList(),
                request.idempotencyKey(),
                request.clientTransactionId(),
                request.originalCreatedAt(),
                request.vehicleNo(),
                request.referenceNo(),
                request.cartageAmount(),
                request.comments());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('SALES:READ')")
    public SaleResponse getById(@PathVariable UUID id) {
        return SaleDtoMapper.toResponse(salesApplicationService.getById(id));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('SALES:READ')")
    public Page<SaleResponse> list(
            @RequestParam(required = false) UUID salesmanId,
            @RequestParam(required = false) SaleStatus status,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) String saleNumberPrefix,
            Pageable pageable) {
        return salesApplicationService
                .list(salesmanId, status, from, to, saleNumberPrefix, pageable)
                .map(SaleDtoMapper::toResponse);
    }

    /** Aggregate count/total of today's (or any date range's) POSTED sales - never paginated/row-limited. */
    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('SALES:READ')")
    public SalesSummaryResponse summary(
            @RequestParam(required = false) UUID salesmanId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to) {
        SalesSummary summary = salesApplicationService.summary(salesmanId, from, to);
        return new SalesSummaryResponse(summary.count(), summary.totalAmount());
    }

    @PostMapping("/{id}/post")
    @PreAuthorize("hasAuthority('SALES:UPDATE')")
    public SaleResponse post(@PathVariable UUID id) {
        return SaleDtoMapper.toResponse(salesApplicationService.postSale(id));
    }
}
