package com.shahbazcom.sales.application.event;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Published after SalesApplicationService.postSale commits - picked up by
 * RealtimeNotificationListener (@TransactionalEventListener, AFTER_COMMIT) and pushed to
 * connected admin/management clients over WebSocket. Deliberately NOT the same mechanism as the
 * outbox_events table: a missed live notification (no admin connected right now) is an
 * acceptable loss, unlike a lost customer-facing invoice email, so this doesn't need durability
 * or retry.
 */
public record InvoicePostedEvent(
        UUID invoiceId, String invoiceNumber, String customerName, BigDecimal totalAmount) {}
