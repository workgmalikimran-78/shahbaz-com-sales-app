package com.shahbazcom.sales.support;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.model.Product;
import com.shahbazcom.sales.domain.model.Sale;
import com.shahbazcom.sales.domain.model.SaleItem;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.enums.InvoiceStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Shared builder for the PDF/receipt formatting tests - both need the same shape of data. */
public final class InvoiceTestFixtures {

    private InvoiceTestFixtures() {}

    public static CompanySettings companySettings() {
        CompanySettings settings = new CompanySettings();
        settings.setCompanyName("Shahbaz & Co.");
        settings.setHeadOfficeAddress("123 Market Street");
        settings.setFactoryAddress("456 Industrial Avenue");
        settings.setDefaultCurrency("USD");
        settings.setInvoicePrefix("INV");
        return settings;
    }

    public static Invoice invoiceWithOneItem() {
        return invoiceWithItems(1);
    }

    /**
     * Builds an invoice with {@code n} distinct line items (SKU-0..SKU-(n-1)), each
     * qty=1/unitPrice=10.00/tax=1.00/lineTotal=11.00 so the aggregate totals are simple round
     * arithmetic (subtotal=10n, taxTotal=n, grandTotal=11n) - avoids BigDecimal-rounding
     * surprises at large n and keeps the fixture's totals trivially verifiable in assertions.
     */
    public static Invoice invoiceWithItems(int n) {
        Customer customer = new Customer();
        customer.setName("Corner Store");
        customer.setCustomerCode("CUST-000042");
        customer.setMobile("555-1234");

        User salesman = new User();
        salesman.setFullName("Demo Salesman");

        Sale sale = new Sale();
        sale.setCustomer(customer);
        sale.setSalesman(salesman);
        sale.setVehicleNo("JZ-8850");
        sale.setReferenceNo("PO-REF-42");

        for (int i = 0; i < n; i++) {
            Product product = new Product();
            product.setName("Test Product " + i);
            product.setSku("SKU-" + i);

            SaleItem item = new SaleItem();
            item.setProduct(product);
            item.setQuantity(BigDecimal.ONE);
            item.setUnitPrice(new BigDecimal("10.00"));
            item.setDiscountAmount(BigDecimal.ZERO);
            item.setTaxAmount(new BigDecimal("1.00"));
            item.setLineTotal(new BigDecimal("11.00"));
            sale.addItem(item);
        }

        BigDecimal subtotal = new BigDecimal("10.00").multiply(BigDecimal.valueOf(n));
        BigDecimal taxTotal = BigDecimal.valueOf(n);
        BigDecimal grandTotal = new BigDecimal("11.00").multiply(BigDecimal.valueOf(n));
        sale.setSubtotal(subtotal);
        sale.setDiscountTotal(BigDecimal.ZERO);
        sale.setTaxTotal(taxTotal);
        sale.setGrandTotal(grandTotal);

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber("INV-000042");
        invoice.setSale(sale);
        invoice.setCustomer(customer);
        invoice.setStatus(InvoiceStatus.ISSUED);
        invoice.setTotalAmount(grandTotal);
        invoice.setAmountPaid(BigDecimal.ZERO);
        invoice.setDueDate(LocalDate.now().plusDays(30));
        return invoice;
    }
}
