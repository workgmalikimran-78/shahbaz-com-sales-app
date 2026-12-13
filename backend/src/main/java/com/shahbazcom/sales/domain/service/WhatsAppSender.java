package com.shahbazcom.sales.domain.service;

public interface WhatsAppSender {

    /**
     * Sends an invoice notification via a pre-approved WhatsApp message template. WhatsApp's
     * Cloud API rejects free-form text/document messages to a customer who hasn't messaged the
     * business within the last 24 hours (error 131047) - since invoice notifications are always
     * business-initiated, a template is the only reliable delivery path. attachment is nullable:
     * pass null when the PDF could not be generated, in which case the implementation may skip
     * the send entirely rather than violate the approved template's fixed structure.
     */
    DeliveryResult sendInvoiceNotification(
            String toNumber, String customerName, String invoiceNumber, String totalAmount, FileAttachment attachment);

    /**
     * Sends a payment receipt notification via a pre-approved WhatsApp message template - same
     * 24-hour customer-service-window rationale as {@link #sendInvoiceNotification}, just a
     * separate template since the two carry different fixed body parameters. attachment is
     * nullable: pass null when the PDF could not be generated.
     */
    DeliveryResult sendPaymentNotification(
            String toNumber, String customerName, String paymentNumber, String totalAmount, FileAttachment attachment);
}
