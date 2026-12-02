package com.shahbazcom.sales.domain.model.enums;

/** Shared by message_delivery_logs (WhatsApp/SMS) and email_delivery_logs. */
public enum DeliveryStatus {
    PENDING,
    SENT,
    DELIVERED,
    FAILED
}
