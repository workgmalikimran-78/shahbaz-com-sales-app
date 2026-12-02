package com.shahbazcom.sales.domain.service;

public interface WhatsAppSender {

    /** @param attachment nullable - pass null for a plain-text message with no document. */
    DeliveryResult send(String toNumber, String body, FileAttachment attachment);
}
