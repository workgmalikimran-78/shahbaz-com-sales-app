package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shahbazcom.sales.domain.model.EmailDeliveryLog;
import com.shahbazcom.sales.domain.model.MessageDeliveryLog;
import com.shahbazcom.sales.domain.model.Notification;
import com.shahbazcom.sales.domain.model.OutboxEvent;
import com.shahbazcom.sales.domain.model.enums.DeliveryStatus;
import com.shahbazcom.sales.domain.model.enums.NotificationChannel;
import com.shahbazcom.sales.domain.model.enums.OutboxEventStatus;
import com.shahbazcom.sales.domain.repository.CompanySettingsRepository;
import com.shahbazcom.sales.domain.repository.EmailDeliveryLogRepository;
import com.shahbazcom.sales.domain.repository.InvoiceRepository;
import com.shahbazcom.sales.domain.repository.MessageDeliveryLogRepository;
import com.shahbazcom.sales.domain.repository.NotificationRepository;
import com.shahbazcom.sales.domain.repository.OutboxEventRepository;
import com.shahbazcom.sales.domain.service.DeliveryResult;
import com.shahbazcom.sales.domain.service.EmailSender;
import com.shahbazcom.sales.domain.service.WhatsAppSender;
import com.shahbazcom.sales.infrastructure.pdf.InvoicePdfGenerator;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * invoiceRepository.findById is left unstubbed in most tests (returns empty by default) - this
 * means generateInvoicePdfAttachment fails and falls back to a null attachment, same as the
 * pre-attachment behavior these tests were originally written against.
 * generatesAndAttachesTheInvoicePdf... is the one test that stubs it to prove the success path.
 */
@ExtendWith(MockitoExtension.class)
class OutboxProcessingServiceTest {

    @Mock private OutboxEventRepository outboxEventRepository;
    @Mock private NotificationRepository notificationRepository;
    @Mock private EmailDeliveryLogRepository emailDeliveryLogRepository;
    @Mock private MessageDeliveryLogRepository messageDeliveryLogRepository;
    @Mock private EmailSender emailSender;
    @Mock private WhatsAppSender whatsAppSender;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private CompanySettingsRepository companySettingsRepository;
    @Mock private InvoicePdfGenerator invoicePdfGenerator;

    private OutboxProcessingService service;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        service = new OutboxProcessingService(
                outboxEventRepository,
                notificationRepository,
                emailDeliveryLogRepository,
                messageDeliveryLogRepository,
                emailSender,
                whatsAppSender,
                invoiceRepository,
                companySettingsRepository,
                invoicePdfGenerator,
                objectMapper,
                20);
        lenientNotificationSaveEchoesArgument();
    }

    private void lenientNotificationSaveEchoesArgument() {
        org.mockito.Mockito.lenient()
                .when(notificationRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void sendsBothEmailAndWhatsAppWhenCustomerHasBothContactMethods() throws Exception {
        OutboxEvent event = invoicePostedEvent("customer@example.com", "15551234567");
        when(emailSender.send(any(), any(), any(), any())).thenReturn(DeliveryResult.success(null));
        when(whatsAppSender.sendInvoiceNotification(any(), any(), any(), any(), any())).thenReturn(DeliveryResult.success("wamid.1"));

        service.processOne(event);

        verify(emailSender).send(org.mockito.ArgumentMatchers.eq("customer@example.com"), any(), any(), any());
        verify(whatsAppSender).sendInvoiceNotification(org.mockito.ArgumentMatchers.eq("15551234567"), any(), any(), any(), any());
        assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.SENT);
        assertThat(event.getAttempts()).isEqualTo(1);
    }

    @Test
    void sendsOnlyEmailWhenCustomerHasNoWhatsappNumber() throws Exception {
        OutboxEvent event = invoicePostedEvent("customer@example.com", null);
        when(emailSender.send(any(), any(), any(), any())).thenReturn(DeliveryResult.success(null));

        service.processOne(event);

        verify(emailSender).send(any(), any(), any(), any());
        verify(whatsAppSender, never()).sendInvoiceNotification(any(), any(), any(), any(), any());
        assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.SENT);
    }

    @Test
    void outboxEventIsStillMarkedSentWhenTheUnderlyingDeliveryFails() throws Exception {
        OutboxEvent event = invoicePostedEvent("customer@example.com", null);
        when(emailSender.send(any(), any(), any(), any())).thenReturn(DeliveryResult.failure("SMTP not configured"));

        service.processOne(event);

        ArgumentCaptor<EmailDeliveryLog> logCaptor = ArgumentCaptor.forClass(EmailDeliveryLog.class);
        verify(emailDeliveryLogRepository).save(logCaptor.capture());
        assertThat(logCaptor.getValue().getStatus()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(logCaptor.getValue().getErrorMessage()).isEqualTo("SMTP not configured");
        // The outbox event itself tracks "did we attempt delivery", not "did the provider
        // accept it" - that finer-grained outcome lives on the delivery log/notification rows.
        assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.SENT);
    }

    @Test
    void malformedPayloadMarksTheEventFailedRatherThanSent() {
        OutboxEvent event = new OutboxEvent();
        event.setEventType("INVOICE_POSTED");
        event.setPayload("not valid json");

        service.processOne(event);

        assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.FAILED);
        verify(emailSender, never()).send(any(), any(), any(), any());
    }

    @Test
    void whatsAppDeliveryLogRecordsTheDestinationNumberAndProviderMessageId() throws Exception {
        OutboxEvent event = invoicePostedEvent(null, "15551234567");
        when(whatsAppSender.sendInvoiceNotification(any(), any(), any(), any(), any())).thenReturn(DeliveryResult.success("wamid.xyz"));

        service.processOne(event);

        ArgumentCaptor<MessageDeliveryLog> logCaptor = ArgumentCaptor.forClass(MessageDeliveryLog.class);
        verify(messageDeliveryLogRepository).save(logCaptor.capture());
        assertThat(logCaptor.getValue().getToNumber()).isEqualTo("15551234567");
        assertThat(logCaptor.getValue().getProviderMessageId()).isEqualTo("wamid.xyz");
        assertThat(logCaptor.getValue().getStatus()).isEqualTo(DeliveryStatus.SENT);

        ArgumentCaptor<Notification> notificationCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, org.mockito.Mockito.atLeastOnce()).save(notificationCaptor.capture());
        assertThat(notificationCaptor.getAllValues())
                .anyMatch(n -> n.getChannel() == NotificationChannel.WHATSAPP);
    }

    @Test
    void generatesAndAttachesTheInvoicePdfWhenTheInvoiceAndCompanySettingsAreAvailable() throws Exception {
        OutboxEvent event = invoicePostedEvent("customer@example.com", null);
        com.shahbazcom.sales.domain.model.Invoice invoice = new com.shahbazcom.sales.domain.model.Invoice();
        com.shahbazcom.sales.domain.model.CompanySettings settings =
                new com.shahbazcom.sales.domain.model.CompanySettings();
        when(invoiceRepository.findById(any())).thenReturn(java.util.Optional.of(invoice));
        when(companySettingsRepository.findFirstByOrderByCreatedAtAsc()).thenReturn(java.util.Optional.of(settings));
        when(invoicePdfGenerator.generate(invoice, settings)).thenReturn(new byte[] {1, 2, 3});
        when(emailSender.send(any(), any(), any(), any())).thenReturn(DeliveryResult.success(null));

        service.processOne(event);

        ArgumentCaptor<com.shahbazcom.sales.domain.service.FileAttachment> attachmentCaptor =
                ArgumentCaptor.forClass(com.shahbazcom.sales.domain.service.FileAttachment.class);
        verify(emailSender).send(any(), any(), any(), attachmentCaptor.capture());
        assertThat(attachmentCaptor.getValue()).isNotNull();
        assertThat(attachmentCaptor.getValue().filename()).isEqualTo("INV-000042.pdf");
        assertThat(attachmentCaptor.getValue().content()).containsExactly(1, 2, 3);
        assertThat(attachmentCaptor.getValue().contentType()).isEqualTo("application/pdf");
    }

    private OutboxEvent invoicePostedEvent(String email, String whatsapp) throws Exception {
        InvoicePostedEventPayload payload = new InvoicePostedEventPayload(
                UUID.randomUUID(), "INV-000042", UUID.randomUUID(), "Corner Store", email, whatsapp,
                new BigDecimal("11.00"));
        OutboxEvent event = new OutboxEvent();
        event.setEventType("INVOICE_POSTED");
        event.setPayload(objectMapper.writeValueAsString(payload));
        event.setStatus(OutboxEventStatus.PENDING);
        event.setAttempts(0);
        return event;
    }
}
