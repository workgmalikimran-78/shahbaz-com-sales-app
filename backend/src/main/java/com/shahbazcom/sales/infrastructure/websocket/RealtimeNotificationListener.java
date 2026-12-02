package com.shahbazcom.sales.infrastructure.websocket;

import com.shahbazcom.sales.application.event.InvoicePostedEvent;
import com.shahbazcom.sales.application.event.LowStockEvent;
import com.shahbazcom.sales.application.event.PaymentReceivedEvent;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * AFTER_COMMIT only - a sale/payment that rolls back must never announce itself as having
 * happened. A plain @EventListener would fire during the transaction, before anyone else could
 * actually query the new row; AFTER_COMMIT guarantees the event and the committed data agree.
 */
@Component
public class RealtimeNotificationListener {

    private static final String DESTINATION = "/topic/admin-notifications";

    private final SimpMessagingTemplate messagingTemplate;

    public RealtimeNotificationListener(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInvoicePosted(InvoicePostedEvent event) {
        messagingTemplate.convertAndSend(
                DESTINATION,
                RealtimeNotification.of(
                        "INVOICE_POSTED",
                        "Invoice " + event.invoiceNumber(),
                        event.customerName() + " - " + event.totalAmount()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPaymentReceived(PaymentReceivedEvent event) {
        messagingTemplate.convertAndSend(
                DESTINATION,
                RealtimeNotification.of(
                        "PAYMENT_RECEIVED",
                        "Payment " + event.paymentNumber(),
                        event.customerName() + " paid " + event.amount()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLowStock(LowStockEvent event) {
        messagingTemplate.convertAndSend(
                DESTINATION,
                RealtimeNotification.of(
                        "LOW_STOCK",
                        "Low stock: " + event.productName(),
                        event.warehouseName() + " has " + event.quantityOnHand() + " left (min "
                                + event.minStockLevel() + ")"));
    }
}
