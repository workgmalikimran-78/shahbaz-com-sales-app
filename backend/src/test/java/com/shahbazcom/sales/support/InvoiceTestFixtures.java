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
        settings.setAddress("123 Market Street");
        settings.setDefaultCurrency("USD");
        settings.setInvoicePrefix("INV");
        return settings;
    }

    public static Invoice invoiceWithOneItem() {
        Customer customer = new Customer();
        customer.setName("Corner Store");
        customer.setCustomerCode("CUST-000042");
        customer.setMobile("555-1234");

        Product product = new Product();
        product.setName("Bottled Water");
        product.setSku("SKU-001");

        SaleItem item = new SaleItem();
        item.setProduct(product);
        item.setQuantity(new BigDecimal("10"));
        item.setUnitPrice(new BigDecimal("1.00"));
        item.setDiscountAmount(BigDecimal.ZERO);
        item.setTaxAmount(new BigDecimal("1.00"));
        item.setLineTotal(new BigDecimal("11.00"));

        User salesman = new User();
        salesman.setFullName("Demo Salesman");

        Sale sale = new Sale();
        sale.setCustomer(customer);
        sale.setSalesman(salesman);
        sale.setSubtotal(new BigDecimal("10.00"));
        sale.setDiscountTotal(BigDecimal.ZERO);
        sale.setTaxTotal(new BigDecimal("1.00"));
        sale.setGrandTotal(new BigDecimal("11.00"));
        sale.addItem(item);

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber("INV-000042");
        invoice.setSale(sale);
        invoice.setCustomer(customer);
        invoice.setStatus(InvoiceStatus.ISSUED);
        invoice.setTotalAmount(new BigDecimal("11.00"));
        invoice.setAmountPaid(BigDecimal.ZERO);
        invoice.setDueDate(LocalDate.now().plusDays(30));
        return invoice;
    }
}
