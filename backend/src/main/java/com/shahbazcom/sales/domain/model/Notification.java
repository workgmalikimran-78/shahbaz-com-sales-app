package com.shahbazcom.sales.domain.model;

import com.shahbazcom.sales.domain.model.enums.NotificationChannel;
import com.shahbazcom.sales.domain.model.enums.NotificationStatus;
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
import org.hibernate.annotations.UuidGenerator;

/**
 * V6 migration models this as "a notification to a user" (recipient_user_id), which fits
 * Phase 8's staff alerts (new invoice, low stock). Phase 7's customer-facing invoice delivery
 * (WhatsApp/email) reuses the same row with recipientUserId left null - the actual customer
 * destination (email address / phone number) lives on the EmailDeliveryLog/MessageDeliveryLog
 * child row instead, same as the schema already separates "a notification" from "a delivery
 * attempt at a specific address".
 */
@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(of = "id")
public class Notification {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "recipient_user_id")
    private UUID recipientUserId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationStatus status = NotificationStatus.PENDING;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "created_by")
    private UUID createdBy;
}
