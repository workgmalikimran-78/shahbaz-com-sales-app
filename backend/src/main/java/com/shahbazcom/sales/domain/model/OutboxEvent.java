package com.shahbazcom.sales.domain.model;

import com.shahbazcom.sales.domain.model.enums.OutboxEventStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

/**
 * Transactional outbox (see docs/ARCHITECTURE.md): a row is written in the SAME transaction as
 * the business event it describes (e.g. SalesApplicationService.postSale), so "the sale posted"
 * and "an event exists to notify about it" can never disagree - no dual-write problem. A
 * separate process (OutboxProcessingService) polls PENDING rows and drives actual delivery;
 * never updated/updatable except for that status/attempts bookkeeping, matching the V7
 * migration (created_at only, no updated_at/created_by).
 */
@Entity
@Table(name = "outbox_events")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(of = "id")
public class OutboxEvent {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "aggregate_type", nullable = false, length = 100)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OutboxEventStatus status = OutboxEventStatus.PENDING;

    @Column(nullable = false)
    private int attempts = 0;

    @Column(name = "last_attempted_at")
    private Instant lastAttemptedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
