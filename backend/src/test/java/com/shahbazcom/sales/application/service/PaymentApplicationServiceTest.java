package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shahbazcom.sales.application.exception.PaymentAllocationException;
import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.model.Payment;
import com.shahbazcom.sales.domain.model.enums.InvoiceStatus;
import com.shahbazcom.sales.domain.model.enums.PaymentMethod;
import com.shahbazcom.sales.domain.model.enums.PaymentStatus;
import com.shahbazcom.sales.domain.repository.CustomerLedgerRepository;
import com.shahbazcom.sales.domain.repository.CustomerRepository;
import com.shahbazcom.sales.domain.repository.InvoiceRepository;
import com.shahbazcom.sales.domain.repository.PaymentAllocationRepository;
import com.shahbazcom.sales.domain.repository.PaymentRepository;
import com.shahbazcom.sales.domain.repository.PaymentRepositoryCustom;
import com.shahbazcom.sales.domain.repository.UserRepository;
import com.shahbazcom.sales.domain.service.SalesNumberGenerator;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.AuditorAware;

@ExtendWith(MockitoExtension.class)
class PaymentApplicationServiceTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private PaymentRepositoryCustom paymentSearchRepository;
    @Mock private PaymentAllocationRepository paymentAllocationRepository;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private UserRepository userRepository;
    @Mock private CustomerLedgerRepository customerLedgerRepository;
    @Mock private SalesNumberGenerator salesNumberGenerator;
    @Mock private AuditorAware<UUID> auditorAware;
    @Mock private org.springframework.context.ApplicationEventPublisher eventPublisher;

    private PaymentApplicationService service;
    private UUID customerId;

    @BeforeEach
    void setUp() {
        service = new PaymentApplicationService(
                paymentRepository,
                paymentSearchRepository,
                paymentAllocationRepository,
                invoiceRepository,
                customerRepository,
                userRepository,
                customerLedgerRepository,
                salesNumberGenerator,
                auditorAware,
                eventPublisher);
        customerId = UUID.randomUUID();
        lenient().when(auditorAware.getCurrentAuditor()).thenReturn(Optional.empty());
        lenient().when(salesNumberGenerator.nextPaymentNumber()).thenReturn("PMT-000001");
        lenient().when(paymentRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void recordPaymentIsIdempotentOnAMatchingKey() {
        UUID idempotencyKey = UUID.randomUUID();
        Payment existing = new Payment();
        when(paymentRepository.findByIdempotencyKey(idempotencyKey)).thenReturn(Optional.of(existing));

        Payment result = service.recordPayment(new CreatePaymentCommand(
                customerId, BigDecimal.TEN, PaymentMethod.CASH, null, idempotencyKey, null, List.of()));

        assertThat(result).isSameAs(existing);
        verify(customerRepository, never()).findById(any());
    }

    @Test
    void recordPaymentRejectsOverAllocation() {
        Customer customer = customerWithBalance("100.00");
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        UUID invoiceId = UUID.randomUUID();
        var command = new CreatePaymentCommand(
                customerId,
                new BigDecimal("10.00"),
                PaymentMethod.CASH,
                null,
                null,
                null,
                List.of(new PaymentAllocationCommand(invoiceId, new BigDecimal("20.00"))));

        assertThatThrownBy(() -> service.recordPayment(command)).isInstanceOf(PaymentAllocationException.class);
    }

    @Test
    void recordPaymentRejectsAllocatingToAnotherCustomersInvoice() {
        Customer customer = customerWithBalance("100.00");
        setId(customer, customerId);
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        Customer anotherCustomer = new Customer();
        setId(anotherCustomer, UUID.randomUUID());
        Invoice invoice = invoiceWithBalance(anotherCustomer, "50.00", "0.00");
        UUID invoiceId = UUID.randomUUID();
        when(invoiceRepository.findById(invoiceId)).thenReturn(Optional.of(invoice));

        var command = new CreatePaymentCommand(
                customerId,
                new BigDecimal("10.00"),
                PaymentMethod.CASH,
                null,
                null,
                null,
                List.of(new PaymentAllocationCommand(invoiceId, new BigDecimal("10.00"))));

        assertThatThrownBy(() -> service.recordPayment(command)).isInstanceOf(PaymentAllocationException.class);
    }

    @Test
    void recordPaymentRejectsAllocatingMoreThanTheInvoicesBalanceDue() {
        Customer customer = customerWithBalance("100.00");
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        Invoice invoice = invoiceWithBalance(customer, "50.00", "40.00"); // balance due = 10.00
        UUID invoiceId = UUID.randomUUID();
        when(invoiceRepository.findById(invoiceId)).thenReturn(Optional.of(invoice));

        var command = new CreatePaymentCommand(
                customerId,
                new BigDecimal("15.00"),
                PaymentMethod.CASH,
                null,
                null,
                null,
                List.of(new PaymentAllocationCommand(invoiceId, new BigDecimal("15.00"))));

        assertThatThrownBy(() -> service.recordPayment(command)).isInstanceOf(PaymentAllocationException.class);
    }

    @Test
    void recordPaymentFullyAllocatedMarksTheInvoicePaidAndUpdatesTheLedger() {
        Customer customer = customerWithBalance("100.00");
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        Invoice invoice = invoiceWithBalance(customer, "50.00", "0.00");
        UUID invoiceId = UUID.randomUUID();
        when(invoiceRepository.findById(invoiceId)).thenReturn(Optional.of(invoice));

        var command = new CreatePaymentCommand(
                customerId,
                new BigDecimal("50.00"),
                PaymentMethod.CASH,
                null,
                null,
                null,
                List.of(new PaymentAllocationCommand(invoiceId, new BigDecimal("50.00"))));

        Payment payment = service.recordPayment(command);

        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThat(invoice.getAmountPaid()).isEqualByComparingTo("50.00");
        assertThat(customer.getOutstandingBalance()).isEqualByComparingTo("50.00"); // 100 - 50
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.ALLOCATED);
        assertThat(payment.getPaymentNumber()).isEqualTo("PMT-000001");
        verify(customerLedgerRepository).save(any());
        verify(paymentAllocationRepository).save(any());
    }

    @Test
    void recordPaymentPartiallyAllocatedMarksTheInvoicePartiallyPaid() {
        Customer customer = customerWithBalance("100.00");
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        Invoice invoice = invoiceWithBalance(customer, "50.00", "0.00");
        UUID invoiceId = UUID.randomUUID();
        when(invoiceRepository.findById(invoiceId)).thenReturn(Optional.of(invoice));

        var command = new CreatePaymentCommand(
                customerId,
                new BigDecimal("20.00"),
                PaymentMethod.CASH,
                null,
                null,
                null,
                List.of(new PaymentAllocationCommand(invoiceId, new BigDecimal("20.00"))));

        service.recordPayment(command);

        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PARTIALLY_PAID);
        assertThat(invoice.getAmountPaid()).isEqualByComparingTo("20.00");
    }

    @Test
    void recordPaymentWithNoAllocationsIsAnAdvancePaymentStillCreditedToTheLedger() {
        Customer customer = customerWithBalance("100.00");
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        var command = new CreatePaymentCommand(
                customerId, new BigDecimal("30.00"), PaymentMethod.CASH, null, null, null, List.of());

        Payment payment = service.recordPayment(command);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.RECORDED);
        assertThat(customer.getOutstandingBalance()).isEqualByComparingTo("70.00");
        verify(customerLedgerRepository).save(any());
        verify(paymentAllocationRepository, never()).save(any());
    }

    private void setId(Object entity, UUID id) {
        try {
            var field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private Customer customerWithBalance(String balance) {
        Customer customer = new Customer();
        customer.setOutstandingBalance(new BigDecimal(balance));
        return customer;
    }

    private Invoice invoiceWithBalance(Customer customer, String totalAmount, String amountPaid) {
        Invoice invoice = new Invoice();
        invoice.setCustomer(customer);
        invoice.setTotalAmount(new BigDecimal(totalAmount));
        invoice.setAmountPaid(new BigDecimal(amountPaid));
        invoice.setStatus(InvoiceStatus.ISSUED);
        return invoice;
    }
}
