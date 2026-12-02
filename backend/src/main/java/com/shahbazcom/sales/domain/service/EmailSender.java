package com.shahbazcom.sales.domain.service;

public interface EmailSender {

    /** @param attachment nullable - pass null for a plain-text email with no attachment. */
    DeliveryResult send(String toAddress, String subject, String body, FileAttachment attachment);
}
