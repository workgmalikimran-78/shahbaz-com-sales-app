package com.shahbazcom.sales.support;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.model.Payment;
import com.shahbazcom.sales.domain.model.PaymentAllocation;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.enums.InvoiceStatus;
import com.shahbazcom.sales.domain.model.enums.PaymentInstrumentType;
import com.shahbazcom.sales.domain.model.enums.PaymentMethod;
import com.shahbazcom.sales.domain.model.enums.PaymentStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Shared builder for the payment PDF/receipt formatting tests - mirrors InvoiceTestFixtures. */
public final class PaymentTestFixtures {

    private PaymentTestFixtures() {}

    public static CompanySettings companySettings() {
        return InvoiceTestFixtures.companySettings();
    }

    public static Payment paymentWithOneCashAllocation() {
        Customer customer = new Customer();
        customer.setName("Corner Store");
        customer.setCustomerCode("CUST-000042");

        User receivedBy = new User();
        receivedBy.setFullName("Demo Salesman");

        Payment payment = new Payment();
        payment.setPaymentNumber("PMT-000007");
        payment.setCustomer(customer);
        payment.setPaymentMethod(PaymentMethod.CASH);
        payment.setAmount(new BigDecimal("11.00"));
        payment.setDiscountAmount(BigDecimal.ZERO);
        payment.setStatus(PaymentStatus.RECORDED);
        payment.setReceivedBy(receivedBy);
        return payment;
    }

    public static List<PaymentAllocation> oneCashAllocation(Payment payment) {
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber("INV-000042");
        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setTotalAmount(new BigDecimal("11.00"));
        invoice.setAmountPaid(new BigDecimal("11.00"));
        invoice.setDueDate(LocalDate.now().plusDays(30));

        PaymentAllocation allocation = new PaymentAllocation();
        allocation.setPayment(payment);
        allocation.setInvoice(invoice);
        allocation.setAllocatedAmount(new BigDecimal("11.00"));
        allocation.setInstrumentType(PaymentInstrumentType.CASH);
        return List.of(allocation);
    }
}
