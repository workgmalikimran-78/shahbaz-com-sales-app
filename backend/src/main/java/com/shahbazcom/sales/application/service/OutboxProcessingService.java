package com.shahbazcom.sales.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.EmailDeliveryLog;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.model.MessageDeliveryLog;
import com.shahbazcom.sales.domain.model.Notification;
import com.shahbazcom.sales.domain.model.OutboxEvent;
import com.shahbazcom.sales.domain.model.enums.DeliveryStatus;
import com.shahbazcom.sales.domain.model.enums.NotificationChannel;
import com.shahbazcom.sales.domain.model.enums.NotificationStatus;
import com.shahbazcom.sales.domain.model.enums.OutboxEventStatus;
import com.shahbazcom.sales.domain.repository.CompanySettingsRepository;
import com.shahbazcom.sales.domain.repository.EmailDeliveryLogRepository;
import com.shahbazcom.sales.domain.repository.InvoiceRepository;
import com.shahbazcom.sales.domain.repository.MessageDeliveryLogRepository;
import com.shahbazcom.sales.domain.repository.NotificationRepository;
import com.shahbazcom.sales.domain.repository.OutboxEventRepository;
import com.shahbazcom.sales.domain.service.DeliveryResult;
import com.shahbazcom.sales.domain.service.EmailSender;
import com.shahbazcom.sales.domain.service.FileAttachment;
import com.shahbazcom.sales.domain.service.WhatsAppSender;
import com.shahbazcom.sales.infrastructure.pdf.InvoicePdfGenerator;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Drains the transactional outbox written by SalesApplicationService.postSale. Deliberately NOT
 * part of the sale-posting transaction - a WhatsApp/email provider being slow or unreachable
 * must never roll back or delay the sale itself (see docs/ARCHITECTURE.md). Disabled in the
 * integration test suite (app.outbox.processing.enabled=false, see AbstractIntegrationTest) so
 * those tests stay deterministic; see docs/IMPLEMENTATION_PLAN.md Phase 7 for what this has and
 * hasn't been verified against.
 */
@Service
@ConditionalOnProperty(prefix = "app.outbox.processing", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OutboxProcessingService {

    private static final Logger log = LoggerFactory.getLogger(OutboxProcessingService.class);

    private final OutboxEventRepository outboxEventRepository;
    private final NotificationRepository notificationRepository;
    private final EmailDeliveryLogRepository emailDeliveryLogRepository;
    private final MessageDeliveryLogRepository messageDeliveryLogRepository;
    private final EmailSender emailSender;
    private final WhatsAppSender whatsAppSender;
    private final InvoiceRepository invoiceRepository;
    private final CompanySettingsRepository companySettingsRepository;
    private final InvoicePdfGenerator pdfGenerator;
    private final ObjectMapper objectMapper;
    private final int batchSize;

    public OutboxProcessingService(
            OutboxEventRepository outboxEventRepository,
            NotificationRepository notificationRepository,
            EmailDeliveryLogRepository emailDeliveryLogRepository,
            MessageDeliveryLogRepository messageDeliveryLogRepository,
            EmailSender emailSender,
            WhatsAppSender whatsAppSender,
            InvoiceRepository invoiceRepository,
            CompanySettingsRepository companySettingsRepository,
            InvoicePdfGenerator pdfGenerator,
            ObjectMapper objectMapper,
            @Value("${app.outbox.processing.batch-size:20}") int batchSize) {
        this.outboxEventRepository = outboxEventRepository;
        this.notificationRepository = notificationRepository;
        this.emailDeliveryLogRepository = emailDeliveryLogRepository;
        this.messageDeliveryLogRepository = messageDeliveryLogRepository;
        this.emailSender = emailSender;
        this.whatsAppSender = whatsAppSender;
        this.invoiceRepository = invoiceRepository;
        this.companySettingsRepository = companySettingsRepository;
        this.pdfGenerator = pdfGenerator;
        this.objectMapper = objectMapper;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${app.outbox.processing.fixed-delay-ms:10000}")
    public void processPendingEvents() {
        List<OutboxEvent> pending =
                outboxEventRepository.findByStatusOrderByCreatedAtAsc(OutboxEventStatus.PENDING, PageRequest.of(0, batchSize));
        for (OutboxEvent event : pending) {
            processOne(event);
        }
    }

    // Deliberately not @Transactional: each save below should commit independently (e.g. the
    // PROCESSING marker must persist even if the send that follows fails), and a scheduled
    // batch of several unrelated events must not become one giant all-or-nothing transaction.
    // A crash between the PROCESSING write and the final SENT/FAILED write leaves a row stuck
    // in PROCESSING with no automatic recovery - a known gap, not yet worth a stale-row sweep.
    void processOne(OutboxEvent event) {
        event.setStatus(OutboxEventStatus.PROCESSING);
        event.setAttempts(event.getAttempts() + 1);
        event.setLastAttemptedAt(Instant.now());
        outboxEventRepository.save(event);

        try {
            switch (event.getEventType()) {
                case "INVOICE_POSTED" -> processInvoicePosted(event);
                default -> log.warn("Unknown outbox event type {} for event {}", event.getEventType(), event.getId());
            }
            event.setStatus(OutboxEventStatus.SENT);
        } catch (Exception e) {
            log.error("Failed to process outbox event {} ({})", event.getId(), event.getEventType(), e);
            event.setStatus(OutboxEventStatus.FAILED);
        }
        outboxEventRepository.save(event);
    }

    private void processInvoicePosted(OutboxEvent event) throws Exception {
        InvoicePostedEventPayload payload =
                objectMapper.readValue(event.getPayload(), InvoicePostedEventPayload.class);
        String body = "Dear " + payload.customerName() + ", your invoice " + payload.invoiceNumber() + " for "
                + payload.totalAmount() + " has been posted. Please find the invoice attached. Thank you for your"
                + " business.";
        FileAttachment pdfAttachment = generateInvoicePdfAttachment(payload);

        if (payload.customerEmail() != null && !payload.customerEmail().isBlank()) {
            sendEmail(payload, body, pdfAttachment);
        }
        if (payload.customerWhatsappNumber() != null && !payload.customerWhatsappNumber().isBlank()) {
            sendWhatsApp(payload, body, pdfAttachment);
        }
    }

    // Best-effort: a PDF generation failure (should not normally happen - the invoice was just
    // created) degrades to a plain-text send rather than failing the whole outbox event, since
    // the notification itself is still worth delivering without the attachment.
    private FileAttachment generateInvoicePdfAttachment(InvoicePostedEventPayload payload) {
        try {
            Invoice invoice = invoiceRepository
                    .findById(payload.invoiceId())
                    .orElseThrow(() -> new IllegalStateException("Invoice " + payload.invoiceId() + " not found"));
            CompanySettings settings = companySettingsRepository
                    .findFirstByOrderByCreatedAtAsc()
                    .orElseThrow(() -> new IllegalStateException("No company_settings row exists"));
            byte[] pdf = pdfGenerator.generate(invoice, settings);
            return new FileAttachment(payload.invoiceNumber() + ".pdf", pdf, "application/pdf");
        } catch (Exception e) {
            log.error("Failed to generate invoice PDF for outbox event (invoice {}), sending without attachment",
                    payload.invoiceId(), e);
            return null;
        }
    }

    private void sendEmail(InvoicePostedEventPayload payload, String body, FileAttachment attachment) {
        String subject = "Invoice " + payload.invoiceNumber();
        Notification notification = new Notification();
        notification.setTitle(subject);
        notification.setBody(body);
        notification.setChannel(NotificationChannel.EMAIL);
        notification = notificationRepository.save(notification);

        DeliveryResult result = emailSender.send(payload.customerEmail(), subject, body, attachment);

        EmailDeliveryLog deliveryLog = new EmailDeliveryLog();
        deliveryLog.setNotification(notification);
        deliveryLog.setToAddress(payload.customerEmail());
        deliveryLog.setSubject(subject);
        applyResult(notification, result, deliveryLog::setStatus, deliveryLog::setErrorMessage);
        emailDeliveryLogRepository.save(deliveryLog);
        notificationRepository.save(notification);
    }

    private void sendWhatsApp(InvoicePostedEventPayload payload, String body, FileAttachment attachment) {
        Notification notification = new Notification();
        notification.setTitle("Invoice " + payload.invoiceNumber());
        notification.setBody(body);
        notification.setChannel(NotificationChannel.WHATSAPP);
        notification = notificationRepository.save(notification);

        DeliveryResult result = whatsAppSender.sendInvoiceNotification(
                payload.customerWhatsappNumber(),
                payload.customerName(),
                payload.invoiceNumber(),
                payload.totalAmount().toString(),
                attachment);

        MessageDeliveryLog deliveryLog = new MessageDeliveryLog();
        deliveryLog.setNotification(notification);
        deliveryLog.setChannel("WHATSAPP");
        deliveryLog.setToNumber(payload.customerWhatsappNumber());
        deliveryLog.setProviderMessageId(result.providerMessageId());
        applyResult(notification, result, deliveryLog::setStatus, deliveryLog::setErrorMessage);
        messageDeliveryLogRepository.save(deliveryLog);
        notificationRepository.save(notification);
    }

    private void applyResult(
            Notification notification,
            DeliveryResult result,
            java.util.function.Consumer<DeliveryStatus> statusSetter,
            java.util.function.Consumer<String> errorSetter) {
        if (result.success()) {
            statusSetter.accept(DeliveryStatus.SENT);
            notification.setStatus(NotificationStatus.SENT);
            notification.setSentAt(Instant.now());
        } else {
            statusSetter.accept(DeliveryStatus.FAILED);
            errorSetter.accept(result.errorMessage());
            notification.setStatus(NotificationStatus.FAILED);
        }
    }
}
