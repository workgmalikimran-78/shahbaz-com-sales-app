package com.shahbazcom.sales.infrastructure.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.support.InvoiceTestFixtures;
import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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
        assertThat(text).contains("Test Product 0");
        assertThat(text).contains("SKU-0"); // item code column
        assertThat(text).contains("Demo Salesman");
        assertThat(text).contains("JZ-8850"); // vehicle no
        assertThat(text).contains("PO-REF-42"); // reference no
        assertThat(text).contains("Customer Signature");
        assertThat(text).contains("Authorized Signature");
        assertThat(text).contains("11.00"); // grand total
        assertThat(text).contains("Page 1 of 1");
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
        assertThat(text).contains("Test Product 0 - Pack of 4, 1L bottles");
    }

    @Test
    void generatedPdfIsNotRenderedWhenCompanyAddressIsAbsent() throws IOException {
        Invoice invoice = InvoiceTestFixtures.invoiceWithOneItem();
        CompanySettings settings = InvoiceTestFixtures.companySettings();
        settings.setHeadOfficeAddress(null);
        settings.setFactoryAddress(null);
        settings.setTaxRegistrationNo(null);

        byte[] pdfBytes = generator.generate(invoice, settings);

        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            assertThat(document.getNumberOfPages()).isEqualTo(1);
        }
    }

    @Test
    void generatedPdfRendersWithoutALogoWhenNoneIsConfigured() throws IOException {
        Invoice invoice = InvoiceTestFixtures.invoiceWithOneItem();
        CompanySettings settings = InvoiceTestFixtures.companySettings();
        settings.setLogoDataUri(null);

        byte[] pdfBytes = generator.generate(invoice, settings);

        assertThat(pdfBytes).isNotEmpty();
    }

    @Test
    void generatedPdfRendersWithoutALogoWhenTheDataUriIsMalformed() throws IOException {
        Invoice invoice = InvoiceTestFixtures.invoiceWithOneItem();
        CompanySettings settings = InvoiceTestFixtures.companySettings();
        settings.setLogoDataUri("not-a-real-data-uri");

        byte[] pdfBytes = generator.generate(invoice, settings);

        assertThat(pdfBytes).isNotEmpty();
    }

    /**
     * Expected page counts given this class's fixed layout constants (FULL_HEADER_HEIGHT=195,
     * CONDENSED_HEADER_HEIGHT=30, TABLE_HEADER_HEIGHT=18, ROW_HEIGHT=16, FOOTER_BLOCK_HEIGHT=190
     * on an A4 page with MARGIN=40): first-page capacity is 22 rows, continuation-page capacity
     * is 32 rows. 1/10 items fit on page 1 alone; 30 needs a second page (22 + 8); 100 needs four
     * (22 + 32 + 32 + 14).
     */
    @ParameterizedTest
    @ValueSource(ints = {1, 10, 30, 100})
    void rendersTheExpectedPageCountForVaryingItemCounts(int itemCount) throws IOException {
        Invoice invoice = InvoiceTestFixtures.invoiceWithItems(itemCount);
        CompanySettings settings = InvoiceTestFixtures.companySettings();

        byte[] pdfBytes = generator.generate(invoice, settings);

        int expectedPages = expectedPageCount(itemCount);
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            assertThat(document.getNumberOfPages()).isEqualTo(expectedPages);

            String fullText = new PDFTextStripper().getText(document);
            assertThat(fullText).contains("Page 1 of " + expectedPages);
            assertThat(fullText).contains("Page " + expectedPages + " of " + expectedPages);

            // Every SKU appears exactly once across the whole document - catches a row being
            // silently dropped or duplicated across a page boundary. Word-boundary matching
            // (not a plain substring search) avoids "SKU-1" falsely matching inside "SKU-10".
            for (int i = 0; i < itemCount; i++) {
                assertThat(countMatches(fullText, "\\bSKU-" + i + "\\b")).isEqualTo(1);
            }

            // The financial summary and signatures must appear only on the last page - proves
            // the summary block stayed together rather than being split or duplicated.
            PDFTextStripper perPageStripper = new PDFTextStripper();
            for (int page = 1; page <= expectedPages; page++) {
                perPageStripper.setStartPage(page);
                perPageStripper.setEndPage(page);
                String pageText = perPageStripper.getText(document);
                if (page < expectedPages) {
                    assertThat(pageText).doesNotContain("Grand Total").doesNotContain("Balance Due");
                } else {
                    assertThat(pageText).contains("Grand Total").contains("Balance Due").contains("Authorized Signature");
                }
            }
        }
    }

    private static int expectedPageCount(int itemCount) {
        int firstPageRows = 22;
        int contPageRows = 32;
        if (itemCount <= firstPageRows) {
            return 1;
        }
        int remaining = itemCount - firstPageRows;
        return 1 + (int) Math.ceil(remaining / (double) contPageRows);
    }

    private static int countMatches(String text, String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }
}
