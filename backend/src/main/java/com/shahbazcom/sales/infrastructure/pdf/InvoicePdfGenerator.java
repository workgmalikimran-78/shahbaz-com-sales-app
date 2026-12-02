package com.shahbazcom.sales.infrastructure.pdf;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.model.SaleItem;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;

/**
 * Renders a posted invoice to a one-page A4 PDF using PDFBox directly (Apache-2.0 licensed,
 * unlike iText's AGPL/commercial dual license). No templating engine - the layout is simple
 * enough that direct content-stream drawing is less code and easier to unit-test (via
 * PDFTextStripper asserting the rendered text) than wiring up HTML-to-PDF.
 */
@Component
public class InvoicePdfGenerator {

    private static final float MARGIN = 50f;
    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy").withZone(ZoneOffset.UTC);

    public byte[] generate(Invoice invoice, CompanySettings settings) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            PDFont regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                float y = page.getMediaBox().getHeight() - MARGIN;

                y = writeLine(content, bold, 18, MARGIN, y, settings.getCompanyName());
                if (settings.getAddress() != null) {
                    y = writeLine(content, regular, 10, MARGIN, y - 4, settings.getAddress());
                }
                if (settings.getTaxRegistrationNo() != null) {
                    y = writeLine(
                            content, regular, 10, MARGIN, y - 2, "Tax Reg. No: " + settings.getTaxRegistrationNo());
                }

                y -= 20;
                y = writeLine(content, bold, 16, MARGIN, y, "INVOICE " + invoice.getInvoiceNumber());
                y = writeLine(
                        content,
                        regular,
                        10,
                        MARGIN,
                        y - 4,
                        "Date: " + format(invoice.getCreatedAt()) + "    Due: " + formatDate(invoice.getDueDate()));
                y = writeLine(content, regular, 10, MARGIN, y - 2, "Status: " + invoice.getStatus());

                y -= 20;
                y = writeLine(content, bold, 11, MARGIN, y, "Bill To");
                y = writeLine(
                        content,
                        regular,
                        10,
                        MARGIN,
                        y - 2,
                        invoice.getCustomer().getName() + " (" + invoice.getCustomer().getCustomerCode() + ")");
                if (invoice.getCustomer().getMobile() != null) {
                    y = writeLine(content, regular, 10, MARGIN, y - 2, invoice.getCustomer().getMobile());
                }
                if (invoice.getSale().getSalesman() != null) {
                    y = writeLine(
                            content,
                            regular,
                            10,
                            MARGIN,
                            y - 2,
                            "Salesman: " + invoice.getSale().getSalesman().getFullName());
                }
                if (invoice.getSale().getVehicleNo() != null && !invoice.getSale().getVehicleNo().isBlank()) {
                    y = writeLine(content, regular, 10, MARGIN, y - 2, "Vehicle No: " + invoice.getSale().getVehicleNo());
                }
                if (invoice.getSale().getReferenceNo() != null && !invoice.getSale().getReferenceNo().isBlank()) {
                    y = writeLine(
                            content, regular, 10, MARGIN, y - 2, "Ref No: " + invoice.getSale().getReferenceNo());
                }

                y -= 20;
                y = writeItemsTableHeader(content, bold, y);
                List<SaleItem> items = invoice.getSale().getItems();
                int lineNo = 1;
                for (SaleItem item : items) {
                    y = writeItemsTableRow(content, regular, y, lineNo++, item);
                }

                y -= 20;
                y = writeTotalsRow(content, regular, bold, y, "Subtotal", invoice.getSale().getSubtotal());
                y = writeTotalsRow(content, regular, bold, y, "Discount", invoice.getSale().getDiscountTotal());
                y = writeTotalsRow(content, regular, bold, y, "Tax", invoice.getSale().getTaxTotal());
                if (invoice.getSale().getCartageAmount().signum() != 0) {
                    y = writeTotalsRow(content, regular, bold, y, "Cartage", invoice.getSale().getCartageAmount());
                }
                y = writeTotalsRow(content, bold, bold, y, "Grand Total", invoice.getTotalAmount());
                y = writeTotalsRow(content, regular, bold, y, "Amount Paid", invoice.getAmountPaid());
                y = writeTotalsRow(content, bold, bold, y, "Balance Due", invoice.balanceDue());

                y -= 50;
                writeSignatureLine(content, regular, MARGIN, y, "Customer Signature");
                writeSignatureLine(content, regular, PAGE_WIDTH - MARGIN - 180, y, "Salesman Signature");
            }

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            return output.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to generate invoice PDF for " + invoice.getId(), e);
        }
    }

    private float writeLine(PDPageContentStream content, PDFont font, float size, float x, float y, String text)
            throws IOException {
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(x, y);
        content.showText(text == null ? "" : text);
        content.endText();
        return y - (size + 4);
    }

    private float writeItemsTableHeader(PDPageContentStream content, PDFont bold, float y) throws IOException {
        float[] columns = columnPositions();
        writeLeftAligned(content, bold, 10, columns[0], y, "#");
        writeLeftAligned(content, bold, 10, columns[1], y, "Code");
        writeLeftAligned(content, bold, 10, columns[2], y, "Item Description");
        writeRightAligned(content, bold, 10, columns[3], y, "Qty");
        writeRightAligned(content, bold, 10, columns[4], y, "Price");
        writeRightAligned(content, bold, 10, columns[5], y, "Tax");
        writeRightAligned(content, bold, 10, columns[6], y, "Total");
        return y - 16;
    }

    private float writeItemsTableRow(PDPageContentStream content, PDFont regular, float y, int lineNo, SaleItem item)
            throws IOException {
        float[] columns = columnPositions();
        writeLeftAligned(content, regular, 10, columns[0], y, String.valueOf(lineNo));
        writeLeftAligned(content, regular, 10, columns[1], y, item.getProduct().getSku());
        writeLeftAligned(content, regular, 10, columns[2], y, itemDescription(item));
        writeRightAligned(content, regular, 10, columns[3], y, formatMoney(item.getQuantity()));
        writeRightAligned(content, regular, 10, columns[4], y, formatMoney(item.getUnitPrice()));
        writeRightAligned(content, regular, 10, columns[5], y, formatMoney(item.getTaxAmount()));
        writeRightAligned(content, regular, 10, columns[6], y, formatMoney(item.getLineTotal()));
        return y - 14;
    }

    private void writeSignatureLine(PDPageContentStream content, PDFont font, float x, float y, String label)
            throws IOException {
        content.setLineWidth(0.5f);
        content.moveTo(x, y + 14);
        content.lineTo(x + 160, y + 14);
        content.stroke();
        writeLeftAligned(content, font, 9, x, y, label);
    }

    private void writeLeftAligned(PDPageContentStream content, PDFont font, float size, float x, float y, String text)
            throws IOException {
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(x, y);
        content.showText(text == null ? "" : text);
        content.endText();
    }

    private float writeTotalsRow(
            PDPageContentStream content, PDFont labelFont, PDFont valueFont, float y, String label, BigDecimal value)
            throws IOException {
        float labelX = PAGE_WIDTH - MARGIN - 160;
        content.beginText();
        content.setFont(labelFont, 10);
        content.newLineAtOffset(labelX, y);
        content.showText(label);
        content.endText();
        writeRightAligned(content, valueFont, 10, PAGE_WIDTH - MARGIN, y, formatMoney(value));
        return y - 14;
    }

    /**
     * Mirrors the real paper invoice's "Item Description" column: the product name, plus its
     * description field when one is set (most products don't have one filled in yet - the name
     * alone, e.g. "Butyl Acetate", already serves as the description on today's catalog).
     */
    private String itemDescription(SaleItem item) {
        String name = item.getProduct().getName();
        String description = item.getProduct().getDescription();
        return description == null || description.isBlank() ? name : name + " - " + description;
    }

    private String formatMoney(BigDecimal value) {
        return value == null ? "" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private void writeRightAligned(PDPageContentStream content, PDFont font, float size, float rightX, float y, String text)
            throws IOException {
        float width = font.getStringWidth(text) / 1000 * size;
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(rightX - width, y);
        content.showText(text);
        content.endText();
    }

    private float[] columnPositions() {
        float noX = MARGIN;
        float codeX = noX + 20;
        float itemX = codeX + 80;
        float totalX = PAGE_WIDTH - MARGIN;
        float taxX = totalX - 70;
        float priceX = taxX - 70;
        float qtyX = priceX - 60;
        return new float[] {noX, codeX, itemX, qtyX, priceX, taxX, totalX};
    }

    private String format(java.time.Instant instant) {
        return instant == null ? "" : DATE_FORMAT.format(instant);
    }

    private String formatDate(java.time.LocalDate date) {
        return date == null ? "" : date.format(DateTimeFormatter.ofPattern("dd MMM yyyy"));
    }
}
