package com.shahbazcom.sales.infrastructure.pdf;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Payment;
import com.shahbazcom.sales.domain.model.PaymentAllocation;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Renders a payment collection slip to a single-page, bordered A4 PDF using PDFBox, mirroring
 * {@link InvoicePdfGenerator}'s drawing style. Unlike invoices, a payment slip realistically never
 * has enough bill lines to need pagination (a handful of allocations at most), so that complexity
 * is deliberately dropped here - lines simply run down the page; if a slip ever had enough
 * allocations to overflow a page, rows would run past the totals block rather than paginate (an
 * acceptable simplification given real-world usage, not a defect to engineer around).
 */
@Component
public class PaymentPdfGenerator {

    private static final Logger log = LoggerFactory.getLogger(PaymentPdfGenerator.class);

    private static final float MARGIN = 40f;
    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
    private static final float CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN;
    private static final float USABLE_TOP = PAGE_HEIGHT - MARGIN;
    private static final float LOGO_MAX_HEIGHT = 40f;
    private static final float TABLE_HEADER_HEIGHT = 18f;
    private static final float ROW_HEIGHT = 16f;

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy").withZone(ZoneOffset.UTC);

    public byte[] generate(Payment payment, List<PaymentAllocation> allocations, CompanySettings settings) {
        try (PDDocument document = new PDDocument()) {
            PDFont regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDImageXObject logo = loadLogo(document, settings.getLogoDataUri());

            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                float y = drawHeader(content, regular, bold, settings, payment, logo);

                List<Float> rowBoundaries = new java.util.ArrayList<>();
                rowBoundaries.add(y);
                y = drawTableHeader(content, bold, y);
                rowBoundaries.add(y);

                int lineNo = 0;
                for (PaymentAllocation allocation : allocations) {
                    lineNo++;
                    y = drawAllocationRow(content, regular, y, lineNo, allocation);
                    rowBoundaries.add(y);
                }
                if (allocations.isEmpty()) {
                    lineNo++;
                    y = drawRow(content, regular, y, String.valueOf(lineNo), "-", "", "", "", "",
                            formatMoney(payment.getAmount()));
                    rowBoundaries.add(y);
                }
                if (payment.getDiscountAmount() != null && payment.getDiscountAmount().signum() > 0) {
                    lineNo++;
                    y = drawRow(content, regular, y, String.valueOf(lineNo), "-", "Disc", "", "", "",
                            formatMoney(payment.getDiscountAmount()));
                    rowBoundaries.add(y);
                }
                drawTableGrid(content, rowBoundaries);

                drawTotalsAndFooter(content, regular, bold, y - 10, payment, settings);
            }

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            return output.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to generate payment receipt PDF for " + payment.getId(), e);
        }
    }

    private float drawHeader(
            PDPageContentStream content,
            PDFont regular,
            PDFont bold,
            CompanySettings settings,
            Payment payment,
            PDImageXObject logo)
            throws IOException {
        float y = USABLE_TOP;
        float textX = MARGIN;
        if (logo != null) {
            float scale = LOGO_MAX_HEIGHT / logo.getHeight();
            float width = logo.getWidth() * scale;
            content.drawImage(logo, MARGIN, y - LOGO_MAX_HEIGHT, width, LOGO_MAX_HEIGHT);
            textX = MARGIN + width + 12;
        }

        float textY = y - 2;
        textY = writeLeftAligned(content, bold, 16, textX, textY - 14, settings.getCompanyName());
        String address = settings.getHeadOfficeAddress() != null && !settings.getHeadOfficeAddress().isBlank()
                ? settings.getHeadOfficeAddress()
                : settings.getFactoryAddress();
        if (address != null && !address.isBlank()) {
            writeLeftAligned(content, regular, 9, textX, textY - 12, address);
        }

        float rightX = MARGIN + CONTENT_WIDTH;
        writeRightAligned(content, bold, 16, rightX, y - 16, "PAYMENT RECEIPT");
        writeRightAligned(content, regular, 11, rightX, y - 31, payment.getPaymentNumber());
        writeRightAligned(content, regular, 9, rightX, y - 44, format(payment.getReceivedAt()));

        float ruleY = y - 70;
        content.setLineWidth(1f);
        content.moveTo(MARGIN, ruleY);
        content.lineTo(MARGIN + CONTENT_WIDTH, ruleY);
        content.stroke();

        float gridTop = ruleY - 10;
        float gridBottom = gridTop - 70;
        float gridMidX = MARGIN + CONTENT_WIDTH / 2f;
        drawRect(content, MARGIN, gridBottom, CONTENT_WIDTH, gridTop - gridBottom);
        content.setLineWidth(0.5f);
        content.moveTo(gridMidX, gridTop);
        content.lineTo(gridMidX, gridBottom);
        content.stroke();

        float leftY = gridTop - 14;
        leftY = writeInfoRow(content, regular, bold, MARGIN + 8, gridMidX - 8, leftY, "M/S",
                payment.getCustomer().getName() + " (" + payment.getCustomer().getCustomerCode() + ")");
        writeInfoRow(content, regular, bold, MARGIN + 8, gridMidX - 8, leftY, "Status", payment.getStatus().name());

        float rightColX = gridMidX + 8;
        float rightY = gridTop - 14;
        rightY = writeInfoRow(content, regular, bold, rightColX, rightX - 8, rightY, "Method",
                payment.getPaymentMethod().name().replace('_', ' '));
        String receivedByName = payment.getReceivedBy() == null ? "" : payment.getReceivedBy().getFullName();
        writeInfoRow(content, regular, bold, rightColX, rightX - 8, rightY, "Received By", receivedByName);

        return gridBottom - 10;
    }

    private float[] columnBoundaries() {
        float x0 = MARGIN;
        float x1 = x0 + 25; // S.No
        float x2 = x1 + 75; // Bill No
        float x3 = x2 + 55; // Cash/Cheque
        float x4 = x3 + 70; // Cheque No
        float x5 = x4 + 95; // Bank Name
        float x6 = x5 + 75; // Clearing Date
        float x7 = MARGIN + CONTENT_WIDTH; // Amount
        return new float[] {x0, x1, x2, x3, x4, x5, x6, x7};
    }

    private float drawTableHeader(PDPageContentStream content, PDFont bold, float y) throws IOException {
        float[] c = columnBoundaries();
        float textY = y - 13;
        writeLeftAligned(content, bold, 8, c[0] + 3, textY, "S.No");
        writeLeftAligned(content, bold, 8, c[1] + 3, textY, "Bill No.");
        writeLeftAligned(content, bold, 8, c[2] + 3, textY, "Cash/Cheque");
        writeLeftAligned(content, bold, 8, c[3] + 3, textY, "Cheque No.");
        writeLeftAligned(content, bold, 8, c[4] + 3, textY, "Bank Name");
        writeLeftAligned(content, bold, 8, c[5] + 3, textY, "Clearing Date");
        writeRightAligned(content, bold, 8, c[7] - 3, textY, "Amount");
        return y - TABLE_HEADER_HEIGHT;
    }

    private float drawAllocationRow(
            PDPageContentStream content, PDFont regular, float y, int lineNo, PaymentAllocation allocation)
            throws IOException {
        boolean isCheque = allocation.getInstrumentType() != null
                && allocation.getInstrumentType().name().equals("CHEQUE");
        return drawRow(
                content,
                regular,
                y,
                String.valueOf(lineNo),
                allocation.getInvoice().getInvoiceNumber(),
                isCheque ? "Cheque" : "Cash",
                isCheque ? blankSafe(allocation.getChequeNumber()) : "-",
                isCheque ? blankSafe(allocation.getBankName()) : "-",
                isCheque && allocation.getClearingDate() != null ? allocation.getClearingDate().toString() : "-",
                formatMoney(allocation.getAllocatedAmount()));
    }

    private float drawRow(
            PDPageContentStream content,
            PDFont regular,
            float y,
            String sNo,
            String billNo,
            String instrument,
            String chequeNo,
            String bankName,
            String clearingDate,
            String amount)
            throws IOException {
        float[] c = columnBoundaries();
        float textY = y - 11;
        writeLeftAligned(content, regular, 8, c[0] + 3, textY, sNo);
        writeLeftAligned(content, regular, 8, c[1] + 3, textY, billNo);
        writeLeftAligned(content, regular, 8, c[2] + 3, textY, instrument);
        writeLeftAligned(content, regular, 8, c[3] + 3, textY, chequeNo);
        writeLeftAligned(content, regular, 8, c[4] + 3, textY, bankName);
        writeLeftAligned(content, regular, 8, c[5] + 3, textY, clearingDate);
        writeRightAligned(content, regular, 8, c[7] - 3, textY, amount);
        return y - ROW_HEIGHT;
    }

    private void drawTableGrid(PDPageContentStream content, List<Float> rowBoundaries) throws IOException {
        float[] c = columnBoundaries();
        float top = rowBoundaries.get(0);
        float bottom = rowBoundaries.get(rowBoundaries.size() - 1);

        content.setLineWidth(0.75f);
        for (float x : c) {
            content.moveTo(x, top);
            content.lineTo(x, bottom);
            content.stroke();
        }
        for (float y : rowBoundaries) {
            content.moveTo(c[0], y);
            content.lineTo(c[c.length - 1], y);
            content.stroke();
        }
    }

    private void drawTotalsAndFooter(
            PDPageContentStream content, PDFont regular, PDFont bold, float y, Payment payment, CompanySettings settings)
            throws IOException {
        BigDecimal discount = payment.getDiscountAmount() == null ? BigDecimal.ZERO : payment.getDiscountAmount();
        BigDecimal total = payment.getAmount().add(discount);

        float boxWidth = 230f;
        float boxX = MARGIN + CONTENT_WIDTH - boxWidth;
        float rowHeight = 15f;
        boolean hasDiscount = discount.signum() > 0;
        int rowCount = hasDiscount ? 3 : 2;
        float boxTop = y;
        float boxBottom = boxTop - rowHeight * rowCount;

        content.setNonStrokingColor(0.90f, 0.90f, 0.90f);
        content.addRect(boxX, boxTop - rowHeight * rowCount, boxWidth, rowHeight);
        content.fill();
        content.setNonStrokingColor(0f, 0f, 0f);

        content.setLineWidth(0.75f);
        drawRect(content, boxX, boxBottom, boxWidth, boxTop - boxBottom);
        for (int i = 1; i < rowCount; i++) {
            float lineY = boxTop - rowHeight * i;
            content.moveTo(boxX, lineY);
            content.lineTo(boxX + boxWidth, lineY);
            content.stroke();
        }

        float labelX = boxX + 8;
        float valueRightX = boxX + boxWidth - 8;
        float rowY = boxTop - 11;
        rowY = writeTotalsRow(content, regular, labelX, valueRightX, rowY, "Amount Collected", payment.getAmount(), rowHeight);
        if (hasDiscount) {
            rowY = writeTotalsRow(content, regular, labelX, valueRightX, rowY, "Discount", discount, rowHeight);
        }
        writeTotalsRow(content, bold, labelX, valueRightX, rowY, "Total", total, rowHeight);

        float wordsY = boxBottom - 20;
        writeLeftAligned(
                content, regular, 9, MARGIN, wordsY, "Amount in Words: " + NumberToWordsFormatter.amountToWordsPhrase(total));

        float signatureY = wordsY - 40;
        writeSignatureLine(content, regular, MARGIN, signatureY, "Customer Signature");
        writeSignatureLine(content, regular, MARGIN + CONTENT_WIDTH - 180, signatureY, "Authorized Signature");

        float footerY = signatureY - 28;
        writeCentered(content, bold, 10, MARGIN + CONTENT_WIDTH / 2f, footerY, "Thank you - " + settings.getCompanyName());
        writeCentered(
                content,
                regular,
                8,
                MARGIN + CONTENT_WIDTH / 2f,
                footerY - 12,
                "This is a computer-generated receipt and does not require a physical stamp or signature to be valid.");
    }

    private float writeTotalsRow(
            PDPageContentStream content, PDFont font, float labelX, float valueRightX, float y, String label, BigDecimal value, float rowHeight)
            throws IOException {
        writeLeftAligned(content, font, 10, labelX, y, label);
        writeRightAligned(content, font, 10, valueRightX, y, formatMoney(value));
        return y - rowHeight;
    }

    private void writeSignatureLine(PDPageContentStream content, PDFont font, float x, float y, String label)
            throws IOException {
        content.setLineWidth(0.5f);
        content.moveTo(x, y + 14);
        content.lineTo(x + 160, y + 14);
        content.stroke();
        writeLeftAligned(content, font, 9, x, y, label);
    }

    private float writeInfoRow(
            PDPageContentStream content, PDFont regular, PDFont bold, float labelX, float valueRightX, float y, String label, String value)
            throws IOException {
        writeLeftAligned(content, regular, 9, labelX, y, label);
        writeRightAligned(content, bold, 9, valueRightX, y, value == null ? "" : value);
        return y - 14;
    }

    private void drawRect(PDPageContentStream content, float x, float y, float width, float height) throws IOException {
        content.addRect(x, y, width, height);
        content.stroke();
    }

    private float writeLeftAligned(PDPageContentStream content, PDFont font, float size, float x, float y, String text)
            throws IOException {
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(x, y);
        content.showText(text == null ? "" : text);
        content.endText();
        return y;
    }

    private void writeRightAligned(PDPageContentStream content, PDFont font, float size, float rightX, float y, String text)
            throws IOException {
        String value = text == null ? "" : text;
        float width = font.getStringWidth(value) / 1000 * size;
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(rightX - width, y);
        content.showText(value);
        content.endText();
    }

    private void writeCentered(PDPageContentStream content, PDFont font, float size, float centerX, float y, String text)
            throws IOException {
        float width = font.getStringWidth(text) / 1000 * size;
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(centerX - width / 2f, y);
        content.showText(text);
        content.endText();
    }

    private PDImageXObject loadLogo(PDDocument document, String dataUri) {
        if (dataUri == null || dataUri.isBlank() || !dataUri.startsWith("data:image/")) {
            return null;
        }
        int comma = dataUri.indexOf(',');
        if (comma < 0) {
            return null;
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(dataUri.substring(comma + 1));
            return PDImageXObject.createFromByteArray(document, bytes, "logo");
        } catch (IllegalArgumentException | IOException e) {
            log.warn("Failed to decode company logo data URI; rendering payment receipt without a logo", e);
            return null;
        }
    }

    private String blankSafe(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    private String formatMoney(BigDecimal value) {
        return value == null ? "" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String format(Instant instant) {
        return instant == null ? "" : DATE_FORMAT.format(instant);
    }
}
