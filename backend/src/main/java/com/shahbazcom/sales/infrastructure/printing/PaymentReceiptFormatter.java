package com.shahbazcom.sales.infrastructure.printing;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Payment;
import com.shahbazcom.sales.domain.model.PaymentAllocation;
import java.io.ByteArrayOutputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Formats a payment collection slip as raw ESC/POS byte commands for a thermal receipt printer -
 * mirrors {@link EscPosReceiptFormatter}'s approach and byte commands exactly, for a Payment
 * instead of an Invoice. Byte-formatting only; sending these to an actual printer is a mobile/web
 * transport concern this class has no part in (see EscPosReceiptFormatter's own javadoc).
 */
@Component
public class PaymentReceiptFormatter {

    private static final byte[] INIT = {0x1B, 0x40};
    private static final byte[] ALIGN_LEFT = {0x1B, 0x61, 0x00};
    private static final byte[] ALIGN_CENTER = {0x1B, 0x61, 0x01};
    private static final byte[] BOLD_ON = {0x1B, 0x45, 0x01};
    private static final byte[] BOLD_OFF = {0x1B, 0x45, 0x00};
    private static final byte[] FEED_AND_CUT = {0x1B, 0x64, 0x04, 0x1D, 0x56, 0x42, 0x00};
    private static final byte LF = 0x0A;

    public byte[] format(
            Payment payment,
            List<PaymentAllocation> allocations,
            CompanySettings settings,
            EscPosReceiptFormatter.PaperWidth width) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            out.write(INIT);
            out.write(ALIGN_CENTER);
            out.write(BOLD_ON);
            writeLine(out, settings.getCompanyName());
            out.write(BOLD_OFF);
            String receiptAddress = settings.getHeadOfficeAddress() != null && !settings.getHeadOfficeAddress().isBlank()
                    ? settings.getHeadOfficeAddress()
                    : settings.getFactoryAddress();
            if (receiptAddress != null && !receiptAddress.isBlank()) {
                writeLine(out, receiptAddress);
            }
            writeLine(out, divider(width.columns));

            out.write(ALIGN_LEFT);
            writeLine(out, "Receipt: " + payment.getPaymentNumber());
            writeLine(out, "Customer: " + payment.getCustomer().getName());
            writeLine(out, divider(width.columns));

            for (PaymentAllocation allocation : allocations) {
                boolean isCheque = allocation.getInstrumentType() != null
                        && allocation.getInstrumentType().name().equals("CHEQUE");
                String label = "Bill " + allocation.getInvoice().getInvoiceNumber()
                        + (isCheque ? " (Cheque " + blankSafe(allocation.getChequeNumber()) + ")" : " (Cash)");
                writeLine(out, label);
                writeLine(out, justifyLine(width.columns, "", allocation.getAllocatedAmount().toPlainString()));
            }
            writeLine(out, divider(width.columns));

            BigDecimal discount = payment.getDiscountAmount() == null ? BigDecimal.ZERO : payment.getDiscountAmount();
            BigDecimal total = payment.getAmount().add(discount);
            writeLine(out, justifyLine(width.columns, "Amount", payment.getAmount().toPlainString()));
            if (discount.signum() > 0) {
                writeLine(out, justifyLine(width.columns, "Discount", discount.toPlainString()));
            }
            out.write(BOLD_ON);
            writeLine(out, justifyLine(width.columns, "TOTAL", total.toPlainString()));
            out.write(BOLD_OFF);

            writeLine(out, divider(width.columns));
            out.write(ALIGN_CENTER);
            writeLine(out, "Thank you!");
            out.write(FEED_AND_CUT);
            return out.toByteArray();
        } catch (java.io.IOException e) {
            throw new UncheckedIOException("Failed to format ESC/POS receipt for payment " + payment.getId(), e);
        }
    }

    private void writeLine(ByteArrayOutputStream out, String text) throws java.io.IOException {
        out.write(text.getBytes(StandardCharsets.US_ASCII));
        out.write(LF);
    }

    private String divider(int columns) {
        return "-".repeat(columns);
    }

    private String justifyLine(int columns, String left, String right) {
        int spaces = columns - left.length() - right.length();
        if (spaces < 1) {
            return left + " " + right;
        }
        return left + " ".repeat(spaces) + right;
    }

    private String blankSafe(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}
