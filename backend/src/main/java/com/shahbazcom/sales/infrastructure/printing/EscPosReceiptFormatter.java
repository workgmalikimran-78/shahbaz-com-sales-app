package com.shahbazcom.sales.infrastructure.printing;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.model.SaleItem;
import java.io.ByteArrayOutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;

/**
 * Formats a posted invoice as raw ESC/POS byte commands for a 58mm or 80mm thermal receipt
 * printer. This is ONLY the byte-formatting logic - it does not talk to any printer. Sending
 * these bytes over Bluetooth/USB/network to an actual device is a mobile/web transport concern
 * (see docs/IMPLEMENTATION_PLAN.md Phase 7) that has not been implemented or tested against real
 * hardware; this class is unit-testable (assert the exact byte sequence) independent of that.
 *
 * <p>Command reference: ESC @ (init), ESC a n (justify: 0=left,1=center,2=right), ESC E n
 * (bold on/off), GS V 66 0 (partial cut + feed). Plain ASCII only - no code-page/extended-
 * character handling, since that varies per printer model and is part of the unverified
 * hardware-transport concern, not this formatting logic.
 */
@Component
public class EscPosReceiptFormatter {

    private static final byte[] INIT = {0x1B, 0x40};
    private static final byte[] ALIGN_LEFT = {0x1B, 0x61, 0x00};
    private static final byte[] ALIGN_CENTER = {0x1B, 0x61, 0x01};
    private static final byte[] BOLD_ON = {0x1B, 0x45, 0x01};
    private static final byte[] BOLD_OFF = {0x1B, 0x45, 0x00};
    private static final byte[] FEED_AND_CUT = {0x1B, 0x64, 0x04, 0x1D, 0x56, 0x42, 0x00};
    private static final byte LF = 0x0A;

    public enum PaperWidth {
        MM_58(32),
        MM_80(48);

        final int columns;

        PaperWidth(int columns) {
            this.columns = columns;
        }
    }

    public byte[] format(Invoice invoice, CompanySettings settings, PaperWidth width) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            out.write(INIT);
            out.write(ALIGN_CENTER);
            out.write(BOLD_ON);
            writeLine(out, settings.getCompanyName());
            out.write(BOLD_OFF);
            // One line only - this is a narrow thermal receipt, not the full invoice PDF (which
            // shows both addresses on their own lines). Head office takes priority since that's
            // where the business actually trades from; factory is a fallback when only that's set.
            String receiptAddress = settings.getHeadOfficeAddress() != null && !settings.getHeadOfficeAddress().isBlank()
                    ? settings.getHeadOfficeAddress()
                    : settings.getFactoryAddress();
            if (receiptAddress != null && !receiptAddress.isBlank()) {
                writeLine(out, receiptAddress);
            }
            writeLine(out, divider(width.columns));

            out.write(ALIGN_LEFT);
            writeLine(out, "Invoice: " + invoice.getInvoiceNumber());
            writeLine(out, "Customer: " + invoice.getCustomer().getName());
            writeLine(out, divider(width.columns));

            for (SaleItem item : invoice.getSale().getItems()) {
                writeLine(out, item.getProduct().getName());
                String qtyPrice = item.getQuantity().toPlainString() + " x " + item.getUnitPrice().toPlainString();
                writeLine(out, justifyLine(width.columns, qtyPrice, item.getLineTotal().toPlainString()));
            }
            writeLine(out, divider(width.columns));

            writeLine(out, justifyLine(width.columns, "Subtotal", invoice.getSale().getSubtotal().toPlainString()));
            writeLine(out, justifyLine(width.columns, "Tax", invoice.getSale().getTaxTotal().toPlainString()));
            out.write(BOLD_ON);
            writeLine(out, justifyLine(width.columns, "TOTAL", invoice.getTotalAmount().toPlainString()));
            out.write(BOLD_OFF);
            writeLine(out, justifyLine(width.columns, "Paid", invoice.getAmountPaid().toPlainString()));
            writeLine(out, justifyLine(width.columns, "Balance", invoice.balanceDue().toPlainString()));

            writeLine(out, divider(width.columns));
            out.write(ALIGN_CENTER);
            writeLine(out, "Thank you!");
            out.write(FEED_AND_CUT);
            return out.toByteArray();
        } catch (java.io.IOException e) {
            throw new UncheckedIOException("Failed to format ESC/POS receipt for invoice " + invoice.getId(), e);
        }
    }

    private void writeLine(ByteArrayOutputStream out, String text) throws java.io.IOException {
        out.write(text.getBytes(StandardCharsets.US_ASCII));
        out.write(LF);
    }

    private String divider(int columns) {
        return "-".repeat(columns);
    }

    /** Left-pads `right` to the far right of the line, with `left` starting at column 0. */
    private String justifyLine(int columns, String left, String right) {
        int spaces = columns - left.length() - right.length();
        if (spaces < 1) {
            return left + " " + right;
        }
        return left + " ".repeat(spaces) + right;
    }
}
