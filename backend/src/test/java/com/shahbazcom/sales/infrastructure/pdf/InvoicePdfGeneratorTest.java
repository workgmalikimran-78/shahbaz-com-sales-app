package com.shahbazcom.sales.infrastructure.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.support.InvoiceTestFixtures;
import java.io.IOException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

class InvoicePdfGeneratorTest {

    private final InvoicePdfGenerator generator = new InvoicePdfGenerator();

    @Test
    void generatedPdfContainsTheInvoiceNumberCustomerAndTotals() throws IOException {
        Invoice invoice = InvoiceTestFixtures.invoiceWithOneItem();
        CompanySettings settings = InvoiceTestFixtures.companySettings();

        byte[] pdfBytes = generator.generate(invoice, settings);

        assertThat(pdfBytes).isNotEmpty();
        String text;
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            text = new PDFTextStripper().getText(document);
        }

        assertThat(text).contains("Shahbaz & Co.");
        assertThat(text).contains("INV-000042");
        assertThat(text).contains("Corner Store");
        assertThat(text).contains("Item Description"); // column header
        assertThat(text).contains("Bottled Water");
        assertThat(text).contains("SKU-001"); // item code column
        assertThat(text).contains("Demo Salesman");
        assertThat(text).contains("Customer Signature");
        assertThat(text).contains("Salesman Signature");
        assertThat(text).contains("11.00"); // grand total
    }

    @Test
    void itemDescriptionAppendsTheProductDescriptionWhenOneIsSet() throws IOException {
        Invoice invoice = InvoiceTestFixtures.invoiceWithOneItem();
        invoice.getSale().getItems().get(0).getProduct().setDescription("Pack of 4, 1L bottles");
        CompanySettings settings = InvoiceTestFixtures.companySettings();

        byte[] pdfBytes = generator.generate(invoice, settings);

        String text;
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            text = new PDFTextStripper().getText(document);
        }
        assertThat(text).contains("Bottled Water - Pack of 4, 1L bottles");
    }

    @Test
    void generatedPdfIsNotRenderedWhenCompanyAddressIsAbsent() throws IOException {
        Invoice invoice = InvoiceTestFixtures.invoiceWithOneItem();
        CompanySettings settings = InvoiceTestFixtures.companySettings();
        settings.setAddress(null);
        settings.setTaxRegistrationNo(null);

        byte[] pdfBytes = generator.generate(invoice, settings);

        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            assertThat(document.getNumberOfPages()).isEqualTo(1);
        }
    }
}
