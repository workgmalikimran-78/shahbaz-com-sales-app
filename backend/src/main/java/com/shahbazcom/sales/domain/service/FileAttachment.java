package com.shahbazcom.sales.domain.service;

/** A file to attach to an outgoing email or WhatsApp message - the generated invoice PDF today. */
public record FileAttachment(String filename, byte[] content, String contentType) {}
