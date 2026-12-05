package com.shahbazcom.sales.infrastructure.pdf;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.model.SaleItem;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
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
 * Renders a posted invoice to a bordered, paginated A4 PDF using PDFBox directly (Apache-2.0
 * licensed, unlike iText's AGPL/commercial dual license). No templating engine or table-layout
 * library - the content is simple single-line text per cell, so direct content-stream drawing
 * stays easy to unit-test (via PDFTextStripper asserting the rendered text) without a new
 * dependency.
 *
 * <p>Pagination is plain arithmetic, not a PDFBox dry-run: the financial-summary/signature/footer
 * block is always exactly the same fixed height regardless of invoice content (same 7 summary
 * rows, same signature lines, same footer text every time), and so is each header variant and
 * each item row - so "how many rows fit on a page" is a closed-form calculation shared by the
 * planning pass ({@link #planPages}) and the real drawing pass, rather than two independently
 * computed numbers that could drift apart. Every page - including the last - reserves
 * {@link #FOOTER_BLOCK_HEIGHT} while bucketing items, which guarantees the footer always fits
 * after the last row on whichever page turns out to be last (a few points of unused slack on
 * earlier pages is invisible, not a defect).
 */
@Component
public class InvoicePdfGenerator {

    private static final Logger log = LoggerFactory.getLogger(InvoicePdfGenerator.class);

    private static final float MARGIN = 40f;
    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
    private static final float CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN;
    private static final float USABLE_TOP = PAGE_HEIGHT - MARGIN;

    // Fixed block heights - the single source of truth the planning pass and the drawing pass
    // both consume, so they can never disagree about how much a page can hold.
    private static final float FULL_HEADER_HEIGHT = 195f;
    private static final float CONDENSED_HEADER_HEIGHT = 30f;
    private static final float TABLE_HEADER_HEIGHT = 18f;
    private static final float ROW_HEIGHT = 16f;
    private static final float FOOTER_BLOCK_HEIGHT = 190f;
    private static final float LOGO_MAX_HEIGHT = 40f;

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter LOCAL_DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy");

    public byte[] generate(Invoice invoice, CompanySettings settings) {
        try (PDDocument document = new PDDocument()) {
            PDFont regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDImageXObject logo = loadLogo(document, settings.getLogoDataUri());

            List<SaleItem> items = invoice.getSale().getItems();
            List<PageLayout> plan = planPages(items);
            int totalPages = plan.size();
            int lineNo = 0;

            for (int pageIndex = 0; pageIndex < totalPages; pageIndex++) {
                PageLayout layout = plan.get(pageIndex);
                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);

                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    float y;
                    if (layout.isFirstPage()) {
                        drawFullHeader(content, regular, bold, settings, invoice, logo);
                        y = USABLE_TOP - FULL_HEADER_HEIGHT;
                    } else {
                        drawCondensedHeader(content, regular, bold, settings, invoice);
                        y = USABLE_TOP - CONDENSED_HEADER_HEIGHT;
                    }
                    drawPageStamp(content, regular, pageIndex + 1, totalPages);

                    List<Float> rowBoundaries = new ArrayList<>();
                    rowBoundaries.add(y);
                    y = drawItemsTableHeader(content, bold, y);
                    rowBoundaries.add(y);
                    for (SaleItem item : layout.items()) {
                        lineNo++;
                        y = drawItemsTableRow(content, regular, y, lineNo, item);
                        rowBoundaries.add(y);
                    }
                    drawTableGrid(content, rowBoundaries);

                    if (layout.isLastPage()) {
                        drawFinancialSummaryAndFooter(content, regular, bold, y - 10, invoice, settings);
                    }
                }
            }

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            return output.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to generate invoice PDF for " + invoice.getId(), e);
        }
    }

    private record PageLayout(List<SaleItem> items, boolean isFirstPage, boolean isLastPage) {}

    /**
     * Pure arithmetic bucketing of items into pages - no PDPage/content stream touched here. The
     * result's size is the total page count, known before any real PDFBox object is created, so
     * "Page X of Y" can be stamped on every page without a dry-run render.
     */
    private List<PageLayout> planPages(List<SaleItem> items) {
        int firstPageRows = capacityRows(FULL_HEADER_HEIGHT);
        int contPageRows = capacityRows(CONDENSED_HEADER_HEIGHT);

        List<List<SaleItem>> buckets = new ArrayList<>();
        int index = 0;
        boolean first = true;
        do {
            int capacity = first ? firstPageRows : contPageRows;
            int end = Math.min(items.size(), index + capacity);
            buckets.add(items.subList(index, end));
            index = end;
            first = false;
        } while (index < items.size());

        List<PageLayout> pages = new ArrayList<>();
        for (int i = 0; i < buckets.size(); i++) {
            pages.add(new PageLayout(buckets.get(i), i == 0, i == buckets.size() - 1));
        }
        return pages;
    }

    private int capacityRows(float headerHeight) {
        float usable = (PAGE_HEIGHT - 2 * MARGIN) - headerHeight - TABLE_HEADER_HEIGHT - FOOTER_BLOCK_HEIGHT;
        return Math.max(1, (int) Math.floor(usable / ROW_HEIGHT));
    }

    private void drawFullHeader(
            PDPageContentStream content,
            PDFont regular,
            PDFont bold,
            CompanySettings settings,
            Invoice invoice,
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
        if (settings.getHeadOfficeAddress() != null && !settings.getHeadOfficeAddress().isBlank()) {
            textY = writeLeftAligned(
                    content, regular, 9, textX, textY - 12, "Head Office: " + settings.getHeadOfficeAddress());
        }
        if (settings.getFactoryAddress() != null && !settings.getFactoryAddress().isBlank()) {
            textY = writeLeftAligned(content, regular, 9, textX, textY - 11, "Factory: " + settings.getFactoryAddress());
        }
        if (settings.getTaxRegistrationNo() != null && !settings.getTaxRegistrationNo().isBlank()) {
            writeLeftAligned(content, regular, 9, textX, textY - 11, "Tax Reg. No: " + settings.getTaxRegistrationNo());
        }

        float rightX = MARGIN + CONTENT_WIDTH;
        writeRightAligned(content, bold, 16, rightX, y - 16, "INVOICE");
        writeRightAligned(content, regular, 11, rightX, y - 31, invoice.getInvoiceNumber());
        writeRightAligned(content, regular, 9, rightX, y - 44, statusLabel(invoice));

        float ruleY = y - 70;
        content.setLineWidth(1f);
        content.moveTo(MARGIN, ruleY);
        content.lineTo(MARGIN + CONTENT_WIDTH, ruleY);
        content.stroke();

        float gridTop = ruleY - 10;
        float gridBottom = gridTop - 85;
        float gridMidX = MARGIN + CONTENT_WIDTH / 2f;
        drawRect(content, MARGIN, gridBottom, CONTENT_WIDTH, gridTop - gridBottom);
        content.setLineWidth(0.5f);
        content.moveTo(gridMidX, gridTop);
        content.lineTo(gridMidX, gridBottom);
        content.stroke();

        float leftY = gridTop - 14;
        leftY = writeInfoRow(content, regular, bold, MARGIN + 8, gridMidX - 8, leftY, "Invoice Date", format(invoice.getCreatedAt()));
        leftY = writeInfoRow(content, regular, bold, MARGIN + 8, gridMidX - 8, leftY, "Due Date", formatDate(invoice.getDueDate()));
        leftY = writeInfoRow(content, regular, bold, MARGIN + 8, gridMidX - 8, leftY, "Status", statusLabel(invoice));
        writeInfoRow(
                content, regular, bold, MARGIN + 8, gridMidX - 8, leftY, "Reference No.", blankSafe(invoice.getSale().getReferenceNo()));

        float rightColX = gridMidX + 8;
        float rightY = gridTop - 14;
        rightY = writeInfoRow(
                content, regular, bold, rightColX, rightX - 8, rightY, "Customer",
                invoice.getCustomer().getName() + " (" + invoice.getCustomer().getCustomerCode() + ")");
        rightY = writeInfoRow(content, regular, bold, rightColX, rightX - 8, rightY, "Contact", blankSafe(invoice.getCustomer().getMobile()));
        String salesmanName = invoice.getSale().getSalesman() == null ? "" : invoice.getSale().getSalesman().getFullName();
        rightY = writeInfoRow(content, regular, bold, rightColX, rightX - 8, rightY, "Salesman", salesmanName);
        writeInfoRow(content, regular, bold, rightColX, rightX - 8, rightY, "Vehicle No.", blankSafe(invoice.getSale().getVehicleNo()));
    }

    private void drawCondensedHeader(
            PDPageContentStream content, PDFont regular, PDFont bold, CompanySettings settings, Invoice invoice)
            throws IOException {
        float y = USABLE_TOP - 10;
        writeLeftAligned(content, bold, 11, MARGIN, y, settings.getCompanyName());
        writeRightAligned(content, regular, 10, MARGIN + CONTENT_WIDTH, y, "Invoice " + invoice.getInvoiceNumber() + " (continued)");
        content.setLineWidth(0.5f);
        content.moveTo(MARGIN, y - 8);
        content.lineTo(MARGIN + CONTENT_WIDTH, y - 8);
        content.stroke();
    }

    private void drawPageStamp(PDPageContentStream content, PDFont regular, int pageNumber, int totalPages)
            throws IOException {
        writeRightAligned(content, regular, 8, MARGIN + CONTENT_WIDTH, MARGIN - 20, "Page " + pageNumber + " of " + totalPages);
    }

    private float[] columnBoundaries() {
        float x0 = MARGIN;
        float x1 = x0 + 25;
        float x2 = x1 + 70;
        float x3 = x2 + 170;
        float x4 = x3 + 45;
        float x5 = x4 + 65;
        float x6 = x5 + 65;
        float x7 = MARGIN + CONTENT_WIDTH;
        return new float[] {x0, x1, x2, x3, x4, x5, x6, x7};
    }

    private float drawItemsTableHeader(PDPageContentStream content, PDFont bold, float y) throws IOException {
        float[] c = columnBoundaries();
        float textY = y - 13;
        writeLeftAligned(content, bold, 9, c[0] + 3, textY, "#");
        writeLeftAligned(content, bold, 9, c[1] + 3, textY, "Code");
        writeLeftAligned(content, bold, 9, c[2] + 3, textY, "Item Description");
        writeRightAligned(content, bold, 9, c[4] - 3, textY, "Qty");
        writeRightAligned(content, bold, 9, c[5] - 3, textY, "Unit Price");
        writeRightAligned(content, bold, 9, c[6] - 3, textY, "Tax");
        writeRightAligned(content, bold, 9, c[7] - 3, textY, "Net Amount");
        return y - TABLE_HEADER_HEIGHT;
    }

    private float drawItemsTableRow(PDPageContentStream content, PDFont regular, float y, int lineNo, SaleItem item)
            throws IOException {
        float[] c = columnBoundaries();
        float textY = y - 11;
        writeLeftAligned(content, regular, 9, c[0] + 3, textY, String.valueOf(lineNo));
        writeLeftAligned(content, regular, 9, c[1] + 3, textY, item.getProduct().getSku());
        writeLeftAligned(content, regular, 9, c[2] + 3, textY, itemDescription(item));
        writeRightAligned(content, regular, 9, c[4] - 3, textY, formatMoney(item.getQuantity()));
        writeRightAligned(content, regular, 9, c[5] - 3, textY, formatMoney(item.getUnitPrice()));
        writeRightAligned(content, regular, 9, c[6] - 3, textY, formatMoney(item.getTaxAmount()));
        writeRightAligned(content, regular, 9, c[7] - 3, textY, formatMoney(item.getLineTotal()));
        return y - ROW_HEIGHT;
    }

    /** Draws the outer border, a horizontal rule at every row boundary, and a vertical rule at
     * every column boundary for however many rows actually landed on this page. */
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

    private void drawFinancialSummaryAndFooter(
            PDPageContentStream content, PDFont regular, PDFont bold, float y, Invoice invoice, CompanySettings settings)
            throws IOException {
        float boxWidth = 230f;
        float boxX = MARGIN + CONTENT_WIDTH - boxWidth;
        float rowHeight = 15f;
        int rowCount = 7;
        float boxTop = y;
        float boxBottom = boxTop - rowHeight * rowCount;

        // Highlight Grand Total (row index 4) and Balance Due (row index 6) before drawing the
        // grid/text on top, so the shading sits behind the numbers.
        content.setNonStrokingColor(0.90f, 0.90f, 0.90f);
        content.addRect(boxX, boxTop - rowHeight * 5, boxWidth, rowHeight);
        content.fill();
        content.addRect(boxX, boxTop - rowHeight * 7, boxWidth, rowHeight);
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
        rowY = writeTotalsRow(content, regular, regular, labelX, valueRightX, rowY, "Subtotal", invoice.getSale().getSubtotal(), rowHeight);
        rowY = writeTotalsRow(content, regular, regular, labelX, valueRightX, rowY, "Discount", invoice.getSale().getDiscountTotal(), rowHeight);
        rowY = writeTotalsRow(content, regular, regular, labelX, valueRightX, rowY, "Tax", invoice.getSale().getTaxTotal(), rowHeight);
        rowY = writeTotalsRow(content, regular, regular, labelX, valueRightX, rowY, "Cartage", invoice.getSale().getCartageAmount(), rowHeight);
        rowY = writeTotalsRow(content, bold, bold, labelX, valueRightX, rowY, "Grand Total", invoice.getTotalAmount(), rowHeight);
        rowY = writeTotalsRow(content, regular, regular, labelX, valueRightX, rowY, "Amount Paid", invoice.getAmountPaid(), rowHeight);
        writeTotalsRow(content, bold, bold, labelX, valueRightX, rowY, "Balance Due", invoice.balanceDue(), rowHeight);

        float signatureY = boxBottom - 45;
        writeSignatureLine(content, regular, MARGIN, signatureY, "Customer Signature");
        writeSignatureLine(content, regular, MARGIN + CONTENT_WIDTH - 180, signatureY, "Authorized Signature");

        float footerY = signatureY - 28;
        writeCentered(content, bold, 10, MARGIN + CONTENT_WIDTH / 2f, footerY, "Thank you for your business - " + settings.getCompanyName());
        writeCentered(
                content,
                regular,
                8,
                MARGIN + CONTENT_WIDTH / 2f,
                footerY - 12,
                "This is a computer-generated invoice and does not require a physical stamp or signature to be valid.");
    }

    private float writeTotalsRow(
            PDPageContentStream content,
            PDFont labelFont,
            PDFont valueFont,
            float labelX,
            float valueRightX,
            float y,
            String label,
            BigDecimal value,
            float rowHeight)
            throws IOException {
        writeLeftAligned(content, labelFont, 10, labelX, y, label);
        writeRightAligned(content, valueFont, 10, valueRightX, y, formatMoney(value));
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
            PDPageContentStream content,
            PDFont regular,
            PDFont bold,
            float labelX,
            float valueRightX,
            float y,
            String label,
            String value)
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

    /**
     * Decodes a "data:image/...;base64,..." URI into a drawable image. Never throws - a
     * null/malformed/unreadable logo degrades to the logo-free header layout rather than failing
     * the whole invoice, matching this codebase's existing best-effort philosophy for optional
     * notification attachments.
     */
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
            log.warn("Failed to decode company logo data URI; rendering invoice without a logo", e);
            return null;
        }
    }

    private String statusLabel(Invoice invoice) {
        return invoice.getStatus().name().replace('_', ' ');
    }

    private String blankSafe(String value) {
        return value == null ? "" : value;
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

    private String format(Instant instant) {
        return instant == null ? "" : DATE_FORMAT.format(instant);
    }

    private String formatDate(LocalDate date) {
        return date == null ? "" : date.format(LOCAL_DATE_FORMAT);
    }
}
