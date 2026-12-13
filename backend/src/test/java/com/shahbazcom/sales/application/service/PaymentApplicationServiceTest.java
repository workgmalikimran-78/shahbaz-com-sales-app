package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shahbazcom.sales.application.exception.InvalidPaymentStateException;
import com.shahbazcom.sales.application.exception.PaymentAllocationException;
import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.model.Payment;
import com.shahbazcom.sales.domain.model.PaymentAllocation;
import com.shahbazcom.sales.domain.model.enums.InvoiceStatus;
import com.shahbazcom.sales.domain.model.enums.PaymentInstrumentType;
import com.shahbazcom.sales.domain.model.enums.PaymentMethod;
import com.shahbazcom.sales.domain.model.enums.PaymentStatus;
import com.shahbazcom.sales.domain.repository.CompanySettingsRepository;
import com.shahbazcom.sales.domain.repository.CustomerLedgerRepository;
import com.shahbazcom.sales.domain.repository.CustomerRepository;
import com.shahbazcom.sales.domain.repository.InvoiceRepository;
import com.shahbazcom.sales.domain.repository.PaymentAllocationRepository;
import com.shahbazcom.sales.domain.repository.PaymentRepository;
import com.shahbazcom.sales.domain.repository.PaymentRepositoryCustom;
import com.shahbazcom.sales.domain.repository.PrintLogRepository;
import com.shahbazcom.sales.domain.repository.UserRepository;
import com.shahbazcom.sales.domain.service.EmailSender;
import com.shahbazcom.sales.domain.service.SalesNumberGenerator;
import com.shahbazcom.sales.domain.service.WhatsAppSender;
import com.shahbazcom.sales.infrastructure.pdf.PaymentPdfGenerator;
import com.shahbazcom.sales.infrastructure.printing.PaymentReceiptFormatter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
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
    @Mock private CompanySettingsRepository companySettingsRepository;
    @Mock private PrintLogRepository printLogRepository;
    @Mock private PaymentPdfGenerator pdfGenerator;
    @Mock private PaymentReceiptFormatter receiptFormatter;
    @Mock private EmailSender emailSender;
    @Mock private WhatsAppSender whatsAppSender;

    private PaymentApplicationService service;
    private UUID customerId;

    // Mirrors the allocations the payment would have been saved with in createDraft - postPayment
    // reloads allocations via this repository rather than from the (unpersisted-by-the-mock)
    // Payment/PaymentAllocation graph, so tests stub it explicitly per scenario.
    private final List<PaymentAllocation> storedAllocations = new ArrayList<>();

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
                eventPublisher,
                companySettingsRepository,
                printLogRepository,
                pdfGenerator,
                receiptFormatter,
                emailSender,
                whatsAppSender);
        customerId = UUID.randomUUID();
        lenient().when(auditorAware.getCurrentAuditor()).thenReturn(Optional.empty());
        lenient().when(salesNumberGenerator.nextPaymentNumber()).thenReturn("PMT-000001");
        lenient().when(paymentRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(paymentAllocationRepository.findAllByPaymentId(any())).thenAnswer(inv -> storedAllocations);
    }

    private PaymentAllocationCommand cashAllocation(UUID invoiceId, String amount) {
        return new PaymentAllocationCommand(invoiceId, new BigDecimal(amount), PaymentInstrumentType.CASH, null, null, null);
    }

    /** Posts a freshly-created draft, recording the allocation it was drafted with for postPayment to reload. */
    private Payment createThenPost(CreatePaymentCommand command, Invoice invoice) {
        Payment draft = service.createDraft(command);
        storedAllocations.clear();
        for (PaymentAllocationCommand allocationCommand : command.allocations()) {
            PaymentAllocation allocation = new PaymentAllocation();
            allocation.setPayment(draft);
            allocation.setInvoice(invoice);
            allocation.setAllocatedAmount(allocationCommand.amount());
            allocation.setInstrumentType(allocationCommand.instrumentType());
            storedAllocations.add(allocation);
        }
        when(paymentRepository.findById(any())).thenReturn(Optional.of(draft));
        return service.postPayment(draft.getId());
    }

    @Test
    void createDraftIsIdempotentOnAMatchingKey() {
        UUID idempotencyKey = UUID.randomUUID();
        Payment existing = new Payment();
        when(paymentRepository.findByIdempotencyKey(idempotencyKey)).thenReturn(Optional.of(existing));

        Payment result = service.createDraft(new CreatePaymentCommand(
                customerId, BigDecimal.TEN, PaymentMethod.CASH, null, idempotencyKey, null, null, null, null, List.of()));

        assertThat(result).isSameAs(existing);
        verify(customerRepository, never()).findById(any());
    }

    @Test
    void createDraftStartsInDraftStatus() {
        Customer customer = customerWithBalance("100.00");
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        Payment payment = service.createDraft(new CreatePaymentCommand(
                customerId, new BigDecimal("30.00"), PaymentMethod.CASH, null, null, null, null, null, null, List.of()));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.DRAFT);
        assertThat(payment.getPostedAt()).isNull();
        // Drafting must never touch the customer balance/ledger - only posting does.
        verify(customerRepository, never()).save(any());
        verify(customerLedgerRepository, never()).save(any());
    }

    @Test
    void createDraftRejectsOverAllocation() {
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
                null,
                null,
                null,
                List.of(cashAllocation(invoiceId, "20.00")));

        assertThatThrownBy(() -> service.createDraft(command)).isInstanceOf(PaymentAllocationException.class);
    }

    @Test
    void createDraftRejectsAllocatingToAnotherCustomersInvoice() {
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
                null,
                null,
                null,
                List.of(cashAllocation(invoiceId, "10.00")));

        assertThatThrownBy(() -> service.createDraft(command)).isInstanceOf(PaymentAllocationException.class);
    }

    @Test
    void createDraftRejectsAChequeLineMissingChequeDetails() {
        Customer customer = customerWithBalance("100.00");
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        Invoice invoice = invoiceWithBalance(customer, "50.00", "0.00");
        UUID invoiceId = UUID.randomUUID();
        when(invoiceRepository.findById(invoiceId)).thenReturn(Optional.of(invoice));

        var command = new CreatePaymentCommand(
                customerId,
                new BigDecimal("50.00"),
                PaymentMethod.CHEQUE,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(new PaymentAllocationCommand(
                        invoiceId, new BigDecimal("50.00"), PaymentInstrumentType.CHEQUE, null, null, null)));

        assertThatThrownBy(() -> service.createDraft(command)).isInstanceOf(PaymentAllocationException.class);
    }

    @Test
    void createDraftSavesChequeDetailsOnAChequeLine() {
        Customer customer = customerWithBalance("100.00");
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        Invoice invoice = invoiceWithBalance(customer, "50.00", "0.00");
        UUID invoiceId = UUID.randomUUID();
        when(invoiceRepository.findById(invoiceId)).thenReturn(Optional.of(invoice));

        var command = new CreatePaymentCommand(
                customerId,
                new BigDecimal("50.00"),
                PaymentMethod.CHEQUE,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(new PaymentAllocationCommand(
                        invoiceId,
                        new BigDecimal("50.00"),
                        PaymentInstrumentType.CHEQUE,
                        "CHQ-1",
                        "MBL",
                        LocalDate.of(2026, 12, 20))));

        Payment payment = service.createDraft(command);

        assertThat(payment.getPaymentMethod()).isEqualTo(PaymentMethod.CHEQUE);
        var captor = org.mockito.ArgumentCaptor.forClass(PaymentAllocation.class);
        verify(paymentAllocationRepository).save(captor.capture());
        assertThat(captor.getValue().getChequeNumber()).isEqualTo("CHQ-1");
        assertThat(captor.getValue().getBankName()).isEqualTo("MBL");
        assertThat(captor.getValue().getClearingDate()).isEqualTo(LocalDate.of(2026, 12, 20));
    }

    @Test
    void createDraftSummarizesMixedCashAndChequeLinesAsMixed() {
        Customer customer = customerWithBalance("200.00");
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        Invoice invoiceA = invoiceWithBalance(customer, "50.00", "0.00");
        Invoice invoiceB = invoiceWithBalance(customer, "50.00", "0.00");
        UUID invoiceAId = UUID.randomUUID();
        UUID invoiceBId = UUID.randomUUID();
        when(invoiceRepository.findById(invoiceAId)).thenReturn(Optional.of(invoiceA));
        when(invoiceRepository.findById(invoiceBId)).thenReturn(Optional.of(invoiceB));

        var command = new CreatePaymentCommand(
                customerId,
                new BigDecimal("100.00"),
                PaymentMethod.CASH,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(
                        cashAllocation(invoiceAId, "50.00"),
                        new PaymentAllocationCommand(
                                invoiceBId,
                                new BigDecimal("50.00"),
                                PaymentInstrumentType.CHEQUE,
                                "CHQ-2",
                                "HBL",
                                LocalDate.of(2026, 12, 25))));

        Payment payment = service.createDraft(command);

        assertThat(payment.getPaymentMethod()).isEqualTo(PaymentMethod.MIXED);
    }

    @Test
    void postPaymentOnANonDraftPaymentIsRejected() {
        Payment payment = new Payment();
        payment.setStatus(PaymentStatus.RECORDED);
        UUID id = UUID.randomUUID();
        when(paymentRepository.findById(id)).thenReturn(Optional.of(payment));

        assertThatThrownBy(() -> service.postPayment(id)).isInstanceOf(InvalidPaymentStateException.class);
    }

    @Test
    void updateDraftOnANonDraftPaymentIsRejected() {
        Payment payment = new Payment();
        payment.setStatus(PaymentStatus.RECORDED);
        UUID id = UUID.randomUUID();
        when(paymentRepository.findById(id)).thenReturn(Optional.of(payment));

        var command = new CreatePaymentCommand(
                customerId, BigDecimal.TEN, PaymentMethod.CASH, null, null, null, null, null, null, List.of());

        assertThatThrownBy(() -> service.updateDraft(id, command)).isInstanceOf(InvalidPaymentStateException.class);
    }

    @Test
    void deleteDraftOnANonDraftPaymentIsRejected() {
        Payment payment = new Payment();
        payment.setStatus(PaymentStatus.RECORDED);
        UUID id = UUID.randomUUID();
        when(paymentRepository.findById(id)).thenReturn(Optional.of(payment));

        assertThatThrownBy(() -> service.deleteDraft(id)).isInstanceOf(InvalidPaymentStateException.class);
    }

    @Test
    void deleteDraftRemovesTheDraftAndItsAllocations() {
        Payment payment = new Payment();
        payment.setStatus(PaymentStatus.DRAFT);
        UUID id = UUID.randomUUID();
        when(paymentRepository.findById(id)).thenReturn(Optional.of(payment));

        service.deleteDraft(id);

        verify(paymentAllocationRepository).deleteAllByPaymentId(id);
        verify(paymentRepository).deleteById(id);
    }

    @Test
    void postPaymentRejectsAllocatingMoreThanTheInvoicesCurrentBalanceDue() {
        Customer customer = customerWithBalance("100.00");
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        // Balance due is 10.00 at draft time (passes createDraft's sum check), but by post time
        // another payment has reduced it further to 0 - postPayment must catch this, not just
        // trust whatever was valid when the draft was saved.
        Invoice invoice = invoiceWithBalance(customer, "50.00", "40.00");
        UUID invoiceId = UUID.randomUUID();
        when(invoiceRepository.findById(invoiceId)).thenReturn(Optional.of(invoice));

        var command = new CreatePaymentCommand(
                customerId,
                new BigDecimal("10.00"),
                PaymentMethod.CASH,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(cashAllocation(invoiceId, "10.00")));

        Payment draft = service.createDraft(command);
        storedAllocations.clear();
        PaymentAllocation allocation = new PaymentAllocation();
        allocation.setPayment(draft);
        allocation.setInvoice(invoice);
        allocation.setAllocatedAmount(new BigDecimal("10.00"));
        allocation.setInstrumentType(PaymentInstrumentType.CASH);
        storedAllocations.add(allocation);
        when(paymentRepository.findById(draft.getId())).thenReturn(Optional.of(draft));

        invoice.setAmountPaid(new BigDecimal("50.00")); // now fully paid elsewhere - balance due is 0

        assertThatThrownBy(() -> service.postPayment(draft.getId())).isInstanceOf(PaymentAllocationException.class);
    }

    @Test
    void postPaymentFullyAllocatedMarksTheInvoicePaidAndUpdatesTheLedger() {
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
                null,
                null,
                null,
                List.of(cashAllocation(invoiceId, "50.00")));

        Payment payment = createThenPost(command, invoice);

        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThat(invoice.getAmountPaid()).isEqualByComparingTo("50.00");
        assertThat(customer.getOutstandingBalance()).isEqualByComparingTo("50.00"); // 100 - 50
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.ALLOCATED);
        assertThat(payment.getPostedAt()).isNotNull();
        assertThat(payment.getPaymentNumber()).isEqualTo("PMT-000001");
        verify(customerLedgerRepository).save(any());
    }

    @Test
    void postPaymentPartiallyAllocatedMarksTheInvoicePartiallyPaid() {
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
                null,
                null,
                null,
                List.of(cashAllocation(invoiceId, "20.00")));

        createThenPost(command, invoice);

        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PARTIALLY_PAID);
        assertThat(invoice.getAmountPaid()).isEqualByComparingTo("20.00");
    }

    @Test
    void postPaymentWithNoAllocationsIsAnAdvancePaymentStillCreditedToTheLedger() {
        Customer customer = customerWithBalance("100.00");
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        var command = new CreatePaymentCommand(
                customerId, new BigDecimal("30.00"), PaymentMethod.CASH, null, null, null, null, null, null, List.of());

        Payment draft = service.createDraft(command);
        storedAllocations.clear();
        when(paymentRepository.findById(draft.getId())).thenReturn(Optional.of(draft));

        Payment payment = service.postPayment(draft.getId());

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.RECORDED);
        assertThat(customer.getOutstandingBalance()).isEqualByComparingTo("70.00");
        verify(customerLedgerRepository).save(any());
    }

    @Test
    void postPaymentWithDiscountReducesBalanceByCashPlusDiscountAndAllowsAllocatingBoth() {
        Customer customer = customerWithBalance("100.00");
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        Invoice invoice = invoiceWithBalance(customer, "50.00", "0.00");
        UUID invoiceId = UUID.randomUUID();
        when(invoiceRepository.findById(invoiceId)).thenReturn(Optional.of(invoice));

        // 45.00 cash + 5.00 discount fully settles the 50.00 invoice.
        var command = new CreatePaymentCommand(
                customerId,
                new BigDecimal("45.00"),
                PaymentMethod.CASH,
                null,
                null,
                null,
                new BigDecimal("5.00"),
                null,
                null,
                List.of(cashAllocation(invoiceId, "50.00")));

        Payment payment = createThenPost(command, invoice);

        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThat(invoice.getAmountPaid()).isEqualByComparingTo("50.00");
        assertThat(payment.getDiscountAmount()).isEqualByComparingTo("5.00");
        // 100 - 45 cash - 5 discount = 50.
        assertThat(customer.getOutstandingBalance()).isEqualByComparingTo("50.00");
        verify(customerLedgerRepository, org.mockito.Mockito.times(2)).save(any());
    }

    @Test
    void createDraftRejectsAllocatingMoreThanCashPlusDiscount() {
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
                new BigDecimal("2.00"),
                null,
                null,
                List.of(cashAllocation(invoiceId, "20.00")));

        assertThatThrownBy(() -> service.createDraft(command)).isInstanceOf(PaymentAllocationException.class);
    }

    @Test
    void createDraftLinksARelatedPaymentFromTheSameCustomer() {
        Customer customer = customerWithBalance("100.00");
        setId(customer, customerId);
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        Payment original = new Payment();
        original.setCustomer(customer);
        original.setPaymentNumber("PMT-000001");
        UUID relatedPaymentId = UUID.randomUUID();
        when(paymentRepository.findById(relatedPaymentId)).thenReturn(Optional.of(original));

        var command = new CreatePaymentCommand(
                customerId, new BigDecimal("10.00"), PaymentMethod.CASH, null, null, null, null, relatedPaymentId, null, List.of());

        Payment payment = service.createDraft(command);

        assertThat(payment.getRelatedPayment()).isSameAs(original);
    }

    @Test
    void createDraftRejectsARelatedPaymentFromAnotherCustomer() {
        Customer customer = customerWithBalance("100.00");
        setId(customer, customerId);
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));

        Customer anotherCustomer = new Customer();
        setId(anotherCustomer, UUID.randomUUID());
        Payment original = new Payment();
        original.setCustomer(anotherCustomer);
        original.setPaymentNumber("PMT-000001");
        UUID relatedPaymentId = UUID.randomUUID();
        when(paymentRepository.findById(relatedPaymentId)).thenReturn(Optional.of(original));

        var command = new CreatePaymentCommand(
                customerId, new BigDecimal("10.00"), PaymentMethod.CASH, null, null, null, null, relatedPaymentId, null, List.of());

        assertThatThrownBy(() -> service.createDraft(command)).isInstanceOf(PaymentAllocationException.class);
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
