package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.event.PaymentReceivedEvent;
import com.shahbazcom.sales.application.exception.InvalidPaymentStateException;
import com.shahbazcom.sales.application.exception.PaymentAllocationException;
import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.model.CustomerLedger;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.model.Payment;
import com.shahbazcom.sales.domain.model.PaymentAllocation;
import com.shahbazcom.sales.domain.model.PrintLog;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.enums.InvoiceStatus;
import com.shahbazcom.sales.domain.model.enums.LedgerEntryType;
import com.shahbazcom.sales.domain.model.enums.PaymentInstrumentType;
import com.shahbazcom.sales.domain.model.enums.PaymentMethod;
import com.shahbazcom.sales.domain.model.enums.PaymentStatus;
import com.shahbazcom.sales.domain.model.enums.PrinterType;
import com.shahbazcom.sales.domain.repository.CompanySettingsRepository;
import com.shahbazcom.sales.domain.repository.CustomerLedgerRepository;
import com.shahbazcom.sales.domain.repository.CustomerRepository;
import com.shahbazcom.sales.domain.repository.InvoiceRepository;
import com.shahbazcom.sales.domain.repository.PaymentAllocationRepository;
import com.shahbazcom.sales.domain.repository.PaymentRepository;
import com.shahbazcom.sales.domain.repository.PaymentRepositoryCustom;
import com.shahbazcom.sales.domain.repository.PaymentSearchCriteria;
import com.shahbazcom.sales.domain.repository.PrintLogRepository;
import com.shahbazcom.sales.domain.repository.UserRepository;
import com.shahbazcom.sales.domain.service.DeliveryResult;
import com.shahbazcom.sales.domain.service.EmailSender;
import com.shahbazcom.sales.domain.service.FileAttachment;
import com.shahbazcom.sales.domain.service.SalesNumberGenerator;
import com.shahbazcom.sales.domain.service.WhatsAppSender;
import com.shahbazcom.sales.infrastructure.pdf.PaymentPdfGenerator;
import com.shahbazcom.sales.infrastructure.printing.EscPosReceiptFormatter;
import com.shahbazcom.sales.infrastructure.printing.PaymentReceiptFormatter;
import com.shahbazcom.sales.presentation.dto.payment.PaymentEmailResponse;
import com.shahbazcom.sales.presentation.dto.payment.PaymentWhatsAppResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Module 6 "Payment Voucher and Receipt": capture a customer payment - a collection slip of one
 * or more lines (cash or cheque, each optionally allocated to one of the customer's invoices) -
 * as an editable DRAFT, then POST it once cheques etc. are confirmed, which is the point the
 * invoice balances/customer ledger/outstanding balance actually change. Idempotency-key
 * uniqueness (DB-enforced) plus the explicit check in createDraft is the "do not allow duplicate
 * payment posting" guarantee from the spec.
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
    private final CompanySettingsRepository companySettingsRepository;
    private final PrintLogRepository printLogRepository;
    private final PaymentPdfGenerator pdfGenerator;
    private final PaymentReceiptFormatter receiptFormatter;
    private final EmailSender emailSender;
    private final WhatsAppSender whatsAppSender;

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
            ApplicationEventPublisher eventPublisher,
            CompanySettingsRepository companySettingsRepository,
            PrintLogRepository printLogRepository,
            PaymentPdfGenerator pdfGenerator,
            PaymentReceiptFormatter receiptFormatter,
            EmailSender emailSender,
            WhatsAppSender whatsAppSender) {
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
        this.companySettingsRepository = companySettingsRepository;
        this.printLogRepository = printLogRepository;
        this.pdfGenerator = pdfGenerator;
        this.receiptFormatter = receiptFormatter;
        this.emailSender = emailSender;
        this.whatsAppSender = whatsAppSender;
    }

    @Transactional
    public Payment createDraft(CreatePaymentCommand command) {
        if (command.idempotencyKey() != null) {
            var existing = paymentRepository.findByIdempotencyKey(command.idempotencyKey());
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        Customer customer = resolveCustomer(command.customerId());

        Payment payment = new Payment();
        payment.setPaymentNumber(salesNumberGenerator.nextPaymentNumber());
        payment.setCustomer(customer);
        payment.setIdempotencyKey(command.idempotencyKey());
        payment.setStatus(PaymentStatus.DRAFT);
        payment.setReceivedBy(resolveReceivedBy(command.receivedByUserId()));
        applyHeaderFields(payment, command, customer);
        Payment savedPayment = paymentRepository.save(payment);

        saveAllocations(savedPayment, customer, command.allocations());

        return savedPayment;
    }

    @Transactional
    public Payment updateDraft(UUID id, CreatePaymentCommand command) {
        Payment payment = getById(id);
        if (!payment.isDraft()) {
            throw new InvalidPaymentStateException(
                    "Payment " + id + " is " + payment.getStatus() + ", only a DRAFT payment can be edited.");
        }

        Customer customer = resolveCustomer(command.customerId());
        payment.setCustomer(customer);
        payment.setReceivedBy(resolveReceivedBy(command.receivedByUserId()));
        applyHeaderFields(payment, command, customer);
        Payment savedPayment = paymentRepository.save(payment);

        paymentAllocationRepository.deleteAllByPaymentId(id);
        saveAllocations(savedPayment, customer, command.allocations());

        return savedPayment;
    }

    @Transactional
    public Payment postPayment(UUID id) {
        Payment payment = getById(id);
        if (!payment.isDraft()) {
            throw new InvalidPaymentStateException(
                    "Payment " + id + " is " + payment.getStatus() + ", only a DRAFT payment can be posted.");
        }

        // Re-validated here (not just at draft save time) because the draft may have sat for a
        // while - another payment could have since reduced one of these invoices' balance due.
        List<PaymentAllocation> allocations = paymentAllocationRepository.findAllByPaymentId(id);
        BigDecimal allocatable = payment.getAmount().add(payment.getDiscountAmount());
        BigDecimal totalAllocated =
                allocations.stream().map(PaymentAllocation::getAllocatedAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalAllocated.compareTo(allocatable) > 0) {
            throw new PaymentAllocationException("Total allocated (" + totalAllocated
                    + ") exceeds the payment amount plus discount (" + allocatable + ").");
        }

        Customer customer = payment.getCustomer();

        for (PaymentAllocation allocation : allocations) {
            Invoice invoice = allocation.getInvoice();
            if (allocation.getAllocatedAmount().compareTo(invoice.balanceDue()) > 0) {
                throw new PaymentAllocationException("Allocation of " + allocation.getAllocatedAmount()
                        + " exceeds invoice " + invoice.getInvoiceNumber() + "'s balance due of "
                        + invoice.balanceDue() + ".");
            }
            invoice.setAmountPaid(invoice.getAmountPaid().add(allocation.getAllocatedAmount()));
            invoice.setStatus(
                    invoice.getAmountPaid().compareTo(invoice.getTotalAmount()) >= 0
                            ? InvoiceStatus.PAID
                            : InvoiceStatus.PARTIALLY_PAID);
            invoiceRepository.save(invoice);
        }

        BigDecimal newBalance =
                customer.getOutstandingBalance().subtract(payment.getAmount()).subtract(payment.getDiscountAmount());
        customer.setOutstandingBalance(newBalance);
        customerRepository.save(customer);

        CustomerLedger ledgerEntry = new CustomerLedger();
        ledgerEntry.setCustomer(customer);
        ledgerEntry.setEntryType(LedgerEntryType.CREDIT);
        ledgerEntry.setAmount(payment.getAmount());
        ledgerEntry.setRunningBalance(
                payment.getDiscountAmount().signum() > 0 ? newBalance.add(payment.getDiscountAmount()) : newBalance);
        ledgerEntry.setReferenceType("PAYMENT");
        ledgerEntry.setReferenceId(payment.getId());
        ledgerEntry.setDescription("Payment " + payment.getPaymentNumber());
        ledgerEntry.setCreatedBy(auditorAware.getCurrentAuditor().orElse(null));
        customerLedgerRepository.save(ledgerEntry);

        if (payment.getDiscountAmount().signum() > 0) {
            CustomerLedger discountEntry = new CustomerLedger();
            discountEntry.setCustomer(customer);
            discountEntry.setEntryType(LedgerEntryType.CREDIT);
            discountEntry.setAmount(payment.getDiscountAmount());
            discountEntry.setRunningBalance(newBalance);
            discountEntry.setReferenceType("PAYMENT_DISCOUNT");
            discountEntry.setReferenceId(payment.getId());
            discountEntry.setDescription("Discount on payment " + payment.getPaymentNumber());
            discountEntry.setCreatedBy(auditorAware.getCurrentAuditor().orElse(null));
            customerLedgerRepository.save(discountEntry);
        }

        payment.setStatus(allocations.isEmpty() ? PaymentStatus.RECORDED : PaymentStatus.ALLOCATED);
        payment.setPostedAt(Instant.now());
        Payment postedPayment = paymentRepository.save(payment);

        eventPublisher.publishEvent(new PaymentReceivedEvent(
                postedPayment.getId(), postedPayment.getPaymentNumber(), customer.getName(), postedPayment.getAmount()));

        return postedPayment;
    }

    @Transactional
    public void deleteDraft(UUID id) {
        Payment payment = getById(id);
        if (!payment.isDraft()) {
            throw new InvalidPaymentStateException(
                    "Payment " + id + " is " + payment.getStatus() + ", only a DRAFT payment can be deleted.");
        }
        paymentAllocationRepository.deleteAllByPaymentId(id);
        paymentRepository.deleteById(id);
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

    public byte[] generatePdf(UUID paymentId) {
        Payment payment = getById(paymentId);
        CompanySettings settings = companySettings();
        return pdfGenerator.generate(payment, getAllocations(paymentId), settings);
    }

    public byte[] generateReceipt(UUID paymentId, EscPosReceiptFormatter.PaperWidth width, PrinterType printerType) {
        Payment payment = getById(paymentId);
        CompanySettings settings = companySettings();
        byte[] receipt = receiptFormatter.format(payment, getAllocations(paymentId), settings, width);

        PrintLog printLog = new PrintLog();
        printLog.setPayment(payment);
        printLog.setPrinterType(printerType);
        printLog.setPrintedBy(auditorAware.getCurrentAuditor().orElse(null));
        printLogRepository.save(printLog);

        return receipt;
    }

    /**
     * Manually (re-)sends the payment receipt PDF by email - to the customer's address on file,
     * and to the admin notification address configured on the Settings page, if either is set.
     * Mirrors {@link com.shahbazcom.sales.application.service.InvoiceApplicationService#sendEmail}:
     * a convenience resend, not a logged delivery record. Works regardless of the payment's
     * status (draft or posted), same as invoice email doesn't gate on invoice status either.
     */
    public PaymentEmailResponse sendEmail(UUID paymentId) {
        Payment payment = getById(paymentId);
        CompanySettings settings = companySettings();
        String subject = "Payment Receipt " + payment.getPaymentNumber();
        String body = "Dear " + payment.getCustomer().getName() + ", please find attached receipt "
                + payment.getPaymentNumber() + " for " + payment.getAmount() + ". Thank you for your business.";
        FileAttachment attachment = new FileAttachment(
                payment.getPaymentNumber() + ".pdf", pdfGenerator.generate(payment, getAllocations(paymentId), settings),
                "application/pdf");

        String customerEmail = payment.getCustomer().getEmail();
        boolean customerSent = false;
        String customerError = null;
        if (customerEmail != null && !customerEmail.isBlank()) {
            DeliveryResult result = emailSender.send(customerEmail, subject, body, attachment);
            customerSent = result.success();
            customerError = result.errorMessage();
        } else {
            customerError = "This customer has no email address on file.";
        }

        String adminEmail = settings.getAdminNotificationEmail();
        boolean adminSent = false;
        String adminError = null;
        if (adminEmail != null && !adminEmail.isBlank()) {
            DeliveryResult result = emailSender.send(adminEmail, subject, body, attachment);
            adminSent = result.success();
            adminError = result.errorMessage();
        } else {
            adminError = "No admin notification email is configured in Settings.";
        }

        return new PaymentEmailResponse(customerEmail, customerSent, customerError, adminEmail, adminSent, adminError);
    }

    /**
     * Manually (re-)sends the payment receipt PDF to the customer's WhatsApp number on file, via
     * the WhatsApp Business Cloud API. Same convenience-resend semantics as {@link #sendEmail}.
     */
    public PaymentWhatsAppResponse sendWhatsApp(UUID paymentId) {
        Payment payment = getById(paymentId);
        String whatsappNumber = payment.getCustomer().getWhatsappNumber();

        if (whatsappNumber == null || whatsappNumber.isBlank()) {
            return new PaymentWhatsAppResponse(null, false, "This customer has no WhatsApp number on file.");
        }

        CompanySettings settings = companySettings();
        FileAttachment attachment = new FileAttachment(
                payment.getPaymentNumber() + ".pdf", pdfGenerator.generate(payment, getAllocations(paymentId), settings),
                "application/pdf");

        DeliveryResult result = whatsAppSender.sendPaymentNotification(
                whatsappNumber, payment.getCustomer().getName(), payment.getPaymentNumber(),
                payment.getAmount().toString(), attachment);
        return new PaymentWhatsAppResponse(whatsappNumber, result.success(), result.errorMessage());
    }

    private CompanySettings companySettings() {
        return companySettingsRepository
                .findFirstByOrderByCreatedAtAsc()
                .orElseThrow(() -> new IllegalStateException(
                        "No company_settings row exists - V12 migration should have seeded one."));
    }

    /** Header fields shared by createDraft/updateDraft - never touches invoices/ledger/customer balance. */
    private void applyHeaderFields(Payment payment, CreatePaymentCommand command, Customer customer) {
        BigDecimal discountAmount = command.discountAmount() == null ? BigDecimal.ZERO : command.discountAmount();
        List<PaymentAllocationCommand> allocations =
                command.allocations() == null ? List.of() : command.allocations();

        BigDecimal allocatable = command.amount().add(discountAmount);
        BigDecimal totalAllocated =
                allocations.stream().map(PaymentAllocationCommand::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalAllocated.compareTo(allocatable) > 0) {
            throw new PaymentAllocationException("Total allocated (" + totalAllocated
                    + ") exceeds the payment amount plus discount (" + allocatable + ").");
        }

        payment.setPaymentMethod(resolvePaymentMethod(command.paymentMethod(), allocations));
        payment.setAmount(command.amount());
        payment.setNotes(command.notes());
        payment.setDiscountAmount(discountAmount);
        payment.setRelatedPayment(resolveRelatedPayment(command.relatedPaymentId(), customer));
        if (command.receivedAt() != null) {
            payment.setReceivedAt(command.receivedAt());
        }
    }

    /** A slip with lines of only one instrument keeps that method; mixed cash+cheque lines summarize as MIXED. */
    private PaymentMethod resolvePaymentMethod(PaymentMethod requested, List<PaymentAllocationCommand> allocations) {
        if (allocations.isEmpty()) {
            return requested;
        }
        boolean hasCash = allocations.stream().anyMatch(a -> a.instrumentType() == PaymentInstrumentType.CASH);
        boolean hasCheque = allocations.stream().anyMatch(a -> a.instrumentType() == PaymentInstrumentType.CHEQUE);
        if (hasCash && hasCheque) {
            return PaymentMethod.MIXED;
        }
        return hasCheque ? PaymentMethod.CHEQUE : PaymentMethod.CASH;
    }

    private void saveAllocations(Payment payment, Customer customer, List<PaymentAllocationCommand> allocations) {
        if (allocations == null) {
            return;
        }
        for (PaymentAllocationCommand allocationCommand : allocations) {
            Invoice invoice = invoiceRepository
                    .findById(allocationCommand.invoiceId())
                    .orElseThrow(() -> new ResourceNotFoundException("invoice", allocationCommand.invoiceId()));
            if (!Objects.equals(invoice.getCustomer().getId(), customer.getId())) {
                throw new PaymentAllocationException(
                        "Invoice " + invoice.getInvoiceNumber() + " does not belong to this customer.");
            }

            PaymentInstrumentType instrumentType = allocationCommand.instrumentType() == null
                    ? PaymentInstrumentType.CASH
                    : allocationCommand.instrumentType();
            if (instrumentType == PaymentInstrumentType.CHEQUE
                    && (isBlank(allocationCommand.chequeNumber())
                            || isBlank(allocationCommand.bankName())
                            || allocationCommand.clearingDate() == null)) {
                throw new PaymentAllocationException(
                        "A cheque line for invoice " + invoice.getInvoiceNumber()
                                + " requires a cheque number, bank name, and clearing date.");
            }

            PaymentAllocation allocation = new PaymentAllocation();
            allocation.setPayment(payment);
            allocation.setInvoice(invoice);
            allocation.setAllocatedAmount(allocationCommand.amount());
            allocation.setInstrumentType(instrumentType);
            if (instrumentType == PaymentInstrumentType.CHEQUE) {
                allocation.setChequeNumber(allocationCommand.chequeNumber());
                allocation.setBankName(allocationCommand.bankName());
                allocation.setClearingDate(allocationCommand.clearingDate());
            }
            allocation.setCreatedBy(auditorAware.getCurrentAuditor().orElse(null));
            paymentAllocationRepository.save(allocation);
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private Customer resolveCustomer(UUID customerId) {
        return customerRepository
                .findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("customer", customerId));
    }

    private User resolveReceivedBy(UUID userId) {
        if (userId == null) {
            return null;
        }
        return userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("user", userId));
    }

    private Payment resolveRelatedPayment(UUID relatedPaymentId, Customer customer) {
        if (relatedPaymentId == null) {
            return null;
        }
        Payment related = paymentRepository
                .findById(relatedPaymentId)
                .orElseThrow(() -> new ResourceNotFoundException("payment", relatedPaymentId));
        if (!Objects.equals(related.getCustomer().getId(), customer.getId())) {
            throw new PaymentAllocationException(
                    "Related payment " + related.getPaymentNumber() + " does not belong to this customer.");
        }
        return related;
    }
}
