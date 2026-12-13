package com.shahbazcom.sales.domain.model;

import com.shahbazcom.sales.domain.model.enums.PaymentMethod;
import com.shahbazcom.sales.domain.model.enums.PaymentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "payments")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(of = "id")
public class Payment extends Auditable {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "payment_number", unique = true, length = 30)
    private String paymentNumber;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    private PaymentMethod paymentMethod;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt = Instant.now();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.DRAFT;

    @Column(name = "idempotency_key", unique = true)
    private UUID idempotencyKey;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "received_by")
    private User receivedBy;

    @Column(length = 500)
    private String notes;

    @Column(name = "discount_amount", nullable = false)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "related_payment_id")
    private Payment relatedPayment;

    @Column(name = "posted_at")
    private Instant postedAt;

    @Version
    private long version;

    public BigDecimal unallocatedAmount(BigDecimal alreadyAllocated) {
        return amount.subtract(alreadyAllocated);
    }

    public boolean isDraft() {
        return status == PaymentStatus.DRAFT;
    }
}
