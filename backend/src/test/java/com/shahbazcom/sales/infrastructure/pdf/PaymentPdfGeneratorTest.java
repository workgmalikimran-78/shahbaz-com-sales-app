package com.shahbazcom.sales.infrastructure.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Payment;
import com.shahbazcom.sales.domain.model.PaymentAllocation;
import com.shahbazcom.sales.support.PaymentTestFixtures;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

class PaymentPdfGeneratorTest {

    private final PaymentPdfGenerator generator = new PaymentPdfGenerator();

    @Test
    void generatedPdfContainsThePaymentNumberCustomerAllocationsAndTotal() throws IOException {
        Payment payment = PaymentTestFixtures.paymentWithOneCashAllocation();
        List<PaymentAllocation> allocations = PaymentTestFixtures.oneCashAllocation(payment);
        CompanySettings settings = PaymentTestFixtures.companySettings();

        byte[] pdfBytes = generator.generate(payment, allocations, settings);

        assertThat(pdfBytes).isNotEmpty();
        String text;
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            text = new PDFTextStripper().getText(document);
        }

        assertThat(text).contains("Shahbaz & Co.");
        assertThat(text).contains("PAYMENT RECEIPT");
        assertThat(text).contains("PMT-000007");
        assertThat(text).contains("Corner Store");
        assertThat(text).contains("INV-000042"); // bill no column
        assertThat(text).contains("Cash");
        assertThat(text).contains("Demo Salesman");
        assertThat(text).contains("Customer Signature");
        assertThat(text).contains("Authorized Signature");
        assertThat(text).contains("11.00");
        assertThat(text).contains("Amount in Words");
    }

    @Test
    void includesADiscountRowAndAddsItToTheTotalWhenDiscountIsSet() throws IOException {
        Payment payment = PaymentTestFixtures.paymentWithOneCashAllocation();
        payment.setDiscountAmount(new BigDecimal("5.00"));
        List<PaymentAllocation> allocations = PaymentTestFixtures.oneCashAllocation(payment);
        CompanySettings settings = PaymentTestFixtures.companySettings();

        byte[] pdfBytes = generator.generate(payment, allocations, settings);

        String text;
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            text = new PDFTextStripper().getText(document);
        }

        assertThat(text).contains("Disc");
        assertThat(text).contains("16.00"); // 11.00 amount + 5.00 discount
    }
}
