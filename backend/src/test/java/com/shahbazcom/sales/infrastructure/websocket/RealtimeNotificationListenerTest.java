package com.shahbazcom.sales.infrastructure.websocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import com.shahbazcom.sales.application.event.InvoicePostedEvent;
import com.shahbazcom.sales.application.event.LowStockEvent;
import com.shahbazcom.sales.application.event.PaymentReceivedEvent;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

@ExtendWith(MockitoExtension.class)
class RealtimeNotificationListenerTest {

    @Mock private SimpMessagingTemplate messagingTemplate;

    private RealtimeNotificationListener listener;

    @Test
    void invoicePostedIsBroadcastToTheAdminTopic() {
        listener = new RealtimeNotificationListener(messagingTemplate);
        listener.onInvoicePosted(
                new InvoicePostedEvent(UUID.randomUUID(), "INV-000001", "Corner Store", new BigDecimal("11.00")));

        ArgumentCaptor<RealtimeNotification> captor = ArgumentCaptor.forClass(RealtimeNotification.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/admin-notifications"), captor.capture());
        assertThat(captor.getValue().type()).isEqualTo("INVOICE_POSTED");
        assertThat(captor.getValue().message()).contains("Corner Store").contains("11.00");
    }

    @Test
    void paymentReceivedIsBroadcastToTheAdminTopic() {
        listener = new RealtimeNotificationListener(messagingTemplate);
        listener.onPaymentReceived(
                new PaymentReceivedEvent(UUID.randomUUID(), "PMT-000001", "Corner Store", new BigDecimal("11.00")));

        ArgumentCaptor<RealtimeNotification> captor = ArgumentCaptor.forClass(RealtimeNotification.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/admin-notifications"), captor.capture());
        assertThat(captor.getValue().type()).isEqualTo("PAYMENT_RECEIVED");
    }

    @Test
    void lowStockIsBroadcastToTheAdminTopic() {
        listener = new RealtimeNotificationListener(messagingTemplate);
        listener.onLowStock(new LowStockEvent(
                UUID.randomUUID(), "Bottled Water", "Main Warehouse", new BigDecimal("2"), new BigDecimal("5")));

        verify(messagingTemplate).convertAndSend(eq("/topic/admin-notifications"), any(RealtimeNotification.class));
    }
}
