package com.shahbazcom.sales.infrastructure.printing;

import static org.assertj.core.api.Assertions.assertThat;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Payment;
import com.shahbazcom.sales.domain.model.PaymentAllocation;
import com.shahbazcom.sales.support.PaymentTestFixtures;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class PaymentReceiptFormatterTest {

    private final PaymentReceiptFormatter formatter = new PaymentReceiptFormatter();

    @Test
    void receiptStartsWithInitCommandAndEndsWithFeedAndCut() {
        Payment payment = PaymentTestFixtures.paymentWithOneCashAllocation();
        List<PaymentAllocation> allocations = PaymentTestFixtures.oneCashAllocation(payment);
        CompanySettings settings = PaymentTestFixtures.companySettings();

        byte[] receipt = formatter.format(payment, allocations, settings, EscPosReceiptFormatter.PaperWidth.MM_58);

        assertThat(receipt[0]).isEqualTo((byte) 0x1B);
        assertThat(receipt[1]).isEqualTo((byte) 0x40);

        byte[] tail = new byte[7];
        System.arraycopy(receipt, receipt.length - 7, tail, 0, 7);
        assertThat(tail).containsExactly(new byte[] {0x1B, 0x64, 0x04, 0x1D, 0x56, 0x42, 0x00});
    }

    @Test
    void receiptTextContainsPaymentNumberCustomerAndAllocations() {
        Payment payment = PaymentTestFixtures.paymentWithOneCashAllocation();
        List<PaymentAllocation> allocations = PaymentTestFixtures.oneCashAllocation(payment);
        CompanySettings settings = PaymentTestFixtures.companySettings();

        byte[] receipt = formatter.format(payment, allocations, settings, EscPosReceiptFormatter.PaperWidth.MM_58);
        String text = new String(receipt, StandardCharsets.US_ASCII);

        assertThat(text).contains("PMT-000007");
        assertThat(text).contains("Corner Store");
        assertThat(text).contains("INV-000042");
        assertThat(text).contains("Cash");
        assertThat(text).contains("TOTAL");
        assertThat(text).contains("11.00");
    }
}
