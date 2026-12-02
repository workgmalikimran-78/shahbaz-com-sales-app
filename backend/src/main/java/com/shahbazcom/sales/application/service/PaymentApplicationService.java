package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.event.PaymentReceivedEvent;
import com.shahbazcom.sales.application.exception.PaymentAllocationException;
import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.model.CustomerLedger;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.model.Payment;
import com.shahbazcom.sales.domain.model.PaymentAllocation;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.enums.InvoiceStatus;
import com.shahbazcom.sales.domain.model.enums.LedgerEntryType;
import com.shahbazcom.sales.domain.model.enums.PaymentMethod;
import com.shahbazcom.sales.domain.model.enums.PaymentStatus;
import com.shahbazcom.sales.domain.repository.CustomerLedgerRepository;
import com.shahbazcom.sales.domain.repository.CustomerRepository;
import com.shahbazcom.sales.domain.repository.InvoiceRepository;
import com.shahbazcom.sales.domain.repository.PaymentAllocationRepository;
import com.shahbazcom.sales.domain.repository.PaymentRepository;
import com.shahbazcom.sales.domain.repository.PaymentRepositoryCustom;
import com.shahbazcom.sales.domain.repository.PaymentSearchCriteria;
import com.shahbazcom.sales.domain.repository.UserRepository;
import com.shahbazcom.sales.domain.service.SalesNumberGenerator;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Module 6 "Payment Voucher and Receipt": collect a customer payment, optionally allocate it
 * across one or more of their invoices (partial/advance payments supported), update the
 * customer ledger. Idempotency-key uniqueness (DB-enforced) plus the explicit check here is
 * the "do not allow duplicate payment posting" guarantee from the spec.
 */
@Service
public class PaymentApplicationService {

    private final PaymentRepository paymentRepository;
    private final PaymentRepositoryCustom paymentSearchRepository;
    private final PaymentAllocationRepository paymentAllocationRepository;
    private final InvoiceRepository invoiceRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final CustomerLedgerRepository customerLedgerRepository;
    private final SalesNumberGenerator salesNumberGenerator;
    private final AuditorAware<UUID> auditorAware;
    private final ApplicationEventPublisher eventPublisher;

    public PaymentApplicationService(
            PaymentRepository paymentRepository,
            PaymentRepositoryCustom paymentSearchRepository,
            PaymentAllocationRepository paymentAllocationRepository,
            InvoiceRepository invoiceRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository,
            CustomerLedgerRepository customerLedgerRepository,
            SalesNumberGenerator salesNumberGenerator,
            AuditorAware<UUID> auditorAware,
            ApplicationEventPublisher eventPublisher) {
        this.paymentRepository = paymentRepository;
        this.paymentSearchRepository = paymentSearchRepository;
        this.paymentAllocationRepository = paymentAllocationRepository;
        this.invoiceRepository = invoiceRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
        this.customerLedgerRepository = customerLedgerRepository;
        this.salesNumberGenerator = salesNumberGenerator;
        this.auditorAware = auditorAware;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Payment recordPayment(CreatePaymentCommand command) {
        if (command.idempotencyKey() != null) {
            var existing = paymentRepository.findByIdempotencyKey(command.idempotencyKey());
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        Customer customer = customerRepository
                .findById(command.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("customer", command.customerId()));

        List<PaymentAllocationCommand> allocations =
                command.allocations() == null ? List.of() : command.allocations();
        BigDecimal totalAllocated =
                allocations.stream().map(PaymentAllocationCommand::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalAllocated.compareTo(command.amount()) > 0) {
            throw new PaymentAllocationException(
                    "Total allocated (" + totalAllocated + ") exceeds the payment amount (" + command.amount() + ").");
        }

        Payment payment = new Payment();
        payment.setPaymentNumber(salesNumberGenerator.nextPaymentNumber());
        payment.setCustomer(customer);
        payment.setPaymentMethod(command.paymentMethod());
        payment.setAmount(command.amount());
        payment.setIdempotencyKey(command.idempotencyKey());
        payment.setNotes(command.notes());
        payment.setReceivedBy(resolveReceivedBy(command.receivedByUserId()));
        payment.setStatus(allocations.isEmpty() ? PaymentStatus.RECORDED : PaymentStatus.ALLOCATED);
        Payment savedPayment = paymentRepository.save(payment);

        for (PaymentAllocationCommand allocationCommand : allocations) {
            Invoice invoice = invoiceRepository
                    .findById(allocationCommand.invoiceId())
                    .orElseThrow(() -> new ResourceNotFoundException("invoice", allocationCommand.invoiceId()));
            if (!java.util.Objects.equals(invoice.getCustomer().getId(), customer.getId())) {
                throw new PaymentAllocationException(
                        "Invoice " + invoice.getInvoiceNumber() + " does not belong to this customer.");
            }
            if (allocationCommand.amount().compareTo(invoice.balanceDue()) > 0) {
                throw new PaymentAllocationException("Allocation of " + allocationCommand.amount()
                        + " exceeds invoice " + invoice.getInvoiceNumber() + "'s balance due of "
                        + invoice.balanceDue() + ".");
            }

            invoice.setAmountPaid(invoice.getAmountPaid().add(allocationCommand.amount()));
            invoice.setStatus(
                    invoice.getAmountPaid().compareTo(invoice.getTotalAmount()) >= 0
                            ? InvoiceStatus.PAID
                            : InvoiceStatus.PARTIALLY_PAID);
            invoiceRepository.save(invoice);

            PaymentAllocation allocation = new PaymentAllocation();
            allocation.setPayment(savedPayment);
            allocation.setInvoice(invoice);
            allocation.setAllocatedAmount(allocationCommand.amount());
            allocation.setCreatedBy(auditorAware.getCurrentAuditor().orElse(null));
            paymentAllocationRepository.save(allocation);
        }

        BigDecimal newBalance = customer.getOutstandingBalance().subtract(command.amount());
        customer.setOutstandingBalance(newBalance);
        customerRepository.save(customer);

        CustomerLedger ledgerEntry = new CustomerLedger();
        ledgerEntry.setCustomer(customer);
        ledgerEntry.setEntryType(LedgerEntryType.CREDIT);
        ledgerEntry.setAmount(command.amount());
        ledgerEntry.setRunningBalance(newBalance);
        ledgerEntry.setReferenceType("PAYMENT");
        ledgerEntry.setReferenceId(savedPayment.getId());
        ledgerEntry.setDescription("Payment " + savedPayment.getPaymentNumber());
        ledgerEntry.setCreatedBy(auditorAware.getCurrentAuditor().orElse(null));
        customerLedgerRepository.save(ledgerEntry);

        eventPublisher.publishEvent(new PaymentReceivedEvent(
                savedPayment.getId(), savedPayment.getPaymentNumber(), customer.getName(), savedPayment.getAmount()));

        return savedPayment;
    }

    public Payment getById(UUID id) {
        return paymentRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("payment", id));
    }

    public Page<Payment> list(
            UUID customerId,
            PaymentMethod paymentMethod,
            PaymentStatus status,
            UUID receivedByUserId,
            Instant from,
            Instant to,
            String paymentNumberPrefix,
            Pageable pageable) {
        boolean noFilters = customerId == null
                && paymentMethod == null
                && status == null
                && receivedByUserId == null
                && from == null
                && to == null
                && (paymentNumberPrefix == null || paymentNumberPrefix.isBlank());
        if (noFilters) {
            return paymentRepository.findAll(pageable);
        }
        return paymentSearchRepository.search(
                new PaymentSearchCriteria(
                        customerId, paymentMethod, status, receivedByUserId, from, to, paymentNumberPrefix),
                pageable);
    }

    public List<PaymentAllocation> getAllocations(UUID paymentId) {
        return paymentAllocationRepository.findAllByPaymentId(paymentId);
    }

    private User resolveReceivedBy(UUID userId) {
        if (userId == null) {
            return null;
        }
        return userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("user", userId));
    }
}
