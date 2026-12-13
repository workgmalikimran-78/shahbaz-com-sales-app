package com.shahbazcom.sales.domain.model;

import com.shahbazcom.sales.domain.model.enums.PrintStatus;
import com.shahbazcom.sales.domain.model.enums.PrinterType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

/**
 * Written when a receipt is formatted for printing (InvoiceApplicationService.generateReceipt,
 * PaymentApplicationService.generateReceipt) - this records that the bytes were handed to a
 * client for printing, not that the physical printer actually produced paper (this backend has
 * no visibility into that - see docs/IMPLEMENTATION_PLAN.md Phase 7 for why the transport layer
 * is unverified). Exactly one of {@link #invoice}/{@link #payment} is set per row, enforced by
 * the DB's print_logs_exactly_one_document_check constraint (see V24 migration).
 */
@Entity
@Table(name = "print_logs")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(of = "id")
public class PrintLog {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invoice_id")
    private Invoice invoice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id")
    private Payment payment;

    @Column(name = "printed_by")
    private UUID printedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "printer_type", nullable = false, length = 20)
    private PrinterType printerType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PrintStatus status = PrintStatus.SUCCESS;

    @Column(name = "printed_at", nullable = false)
    private Instant printedAt = Instant.now();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
