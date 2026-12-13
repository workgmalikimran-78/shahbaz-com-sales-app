package com.shahbazcom.sales.domain.model;

import com.shahbazcom.sales.domain.model.enums.PaymentInstrumentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

// Immutable once the parent Payment is posted (reversing a payment creates new ledger/allocation
// activity instead) - but, unlike a posted payment's allocations, these rows ARE replaced
// wholesale while the parent Payment is still DRAFT (see PaymentApplicationService.updateDraft).
@Entity
@Table(name = "payment_allocations")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(of = "id")
public class PaymentAllocation {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @Column(name = "allocated_amount", nullable = false)
    private BigDecimal allocatedAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "instrument_type", nullable = false, length = 10)
    private PaymentInstrumentType instrumentType = PaymentInstrumentType.CASH;

    @Column(name = "cheque_number", length = 50)
    private String chequeNumber;

    @Column(name = "bank_name", length = 100)
    private String bankName;

    @Column(name = "clearing_date")
    private LocalDate clearingDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "created_by")
    private UUID createdBy;
}
