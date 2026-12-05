package com.shahbazcom.sales.infrastructure.printing;

import static org.assertj.core.api.Assertions.assertThat;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.support.InvoiceTestFixtures;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class EscPosReceiptFormatterTest {

    private final EscPosReceiptFormatter formatter = new EscPosReceiptFormatter();

    @Test
    void receiptStartsWithInitCommandAndEndsWithFeedAndCut() {
        Invoice invoice = InvoiceTestFixtures.invoiceWithOneItem();
        CompanySettings settings = InvoiceTestFixtures.companySettings();

        byte[] receipt = formatter.format(invoice, settings, EscPosReceiptFormatter.PaperWidth.MM_58);

        // ESC @ (initialize)
        assertThat(receipt[0]).isEqualTo((byte) 0x1B);
        assertThat(receipt[1]).isEqualTo((byte) 0x40);

        // ESC d 4, GS V 66 0 (feed + partial cut) is the last 7 bytes.
        byte[] tail = new byte[7];
        System.arraycopy(receipt, receipt.length - 7, tail, 0, 7);
        assertThat(tail)
                .containsExactly(new byte[] {0x1B, 0x64, 0x04, 0x1D, 0x56, 0x42, 0x00});
    }

    @Test
    void receiptTextContainsInvoiceNumberCustomerAndLineItems() {
        Invoice invoice = InvoiceTestFixtures.invoiceWithOneItem();
        CompanySettings settings = InvoiceTestFixtures.companySettings();

        byte[] receipt = formatter.format(invoice, settings, EscPosReceiptFormatter.PaperWidth.MM_58);
        String text = new String(receipt, StandardCharsets.US_ASCII);

        assertThat(text).contains("INV-000042");
        assertThat(text).contains("Corner Store");
        assertThat(text).contains("Test Product 0");
        assertThat(text).contains("TOTAL");
        assertThat(text).contains("11.00");
    }

    @Test
    void mm58And80DifferInDividerWidthOnly() {
        Invoice invoice = InvoiceTestFixtures.invoiceWithOneItem();
        CompanySettings settings = InvoiceTestFixtures.companySettings();

        String narrow = new String(
                formatter.format(invoice, settings, EscPosReceiptFormatter.PaperWidth.MM_58), StandardCharsets.US_ASCII);
        String wide = new String(
                formatter.format(invoice, settings, EscPosReceiptFormatter.PaperWidth.MM_80), StandardCharsets.US_ASCII);

        assertThat(narrow).contains("-".repeat(32));
        assertThat(wide).contains("-".repeat(48));
    }
}
