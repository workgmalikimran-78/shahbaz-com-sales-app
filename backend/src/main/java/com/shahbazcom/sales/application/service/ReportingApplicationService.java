package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.presentation.dto.report.DailySalesPoint;
import com.shahbazcom.sales.presentation.dto.report.InvoiceReportCategorySummaryResponse;
import com.shahbazcom.sales.presentation.dto.report.InvoiceReportEntryResponse;
import com.shahbazcom.sales.presentation.dto.report.InvoiceReportLineItemResponse;
import com.shahbazcom.sales.presentation.dto.report.InvoiceReportProductSummaryResponse;
import com.shahbazcom.sales.presentation.dto.report.InvoiceReportResponse;
import com.shahbazcom.sales.presentation.dto.report.LowStockProductResponse;
import com.shahbazcom.sales.presentation.dto.report.PaymentCollectionSummaryResponse;
import com.shahbazcom.sales.presentation.dto.report.ReceivablesAgingResponse;
import com.shahbazcom.sales.presentation.dto.report.SalesSummaryResponse;
import com.shahbazcom.sales.presentation.dto.report.SalesmanLeaderboardResponse;
import com.shahbazcom.sales.presentation.dto.report.TopCustomerResponse;
import com.shahbazcom.sales.presentation.dto.report.TopProductResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Deliberately JdbcTemplate, not the JPA repositories - these are read-only aggregate queries
 * (SUM/COUNT/GROUP BY) over Group D tables, not entity graphs the application ever mutates, so
 * there's no reason to pay JPA's object-mapping cost or risk accidentally triggering lazy-load
 * N+1s across thousands of rows. The 8 reports below are the KPIs/reports unambiguously implied
 * by what Phases 2/5 actually built (sales, invoices, payments, inventory) - the original spec's
 * exact "12 named reports" text wasn't available to cross-check titles against when this was
 * written, so these were chosen for real business value rather than guessed to match a count.
 */
@Service
public class ReportingApplicationService {

    private final JdbcTemplate jdbcTemplate;

    public ReportingApplicationService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public SalesSummaryResponse salesSummary(LocalDate from, LocalDate to) {
        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) AS cnt,
                       COALESCE(SUM(grand_total), 0) AS total,
                       COALESCE(SUM(tax_total), 0) AS tax,
                       COALESCE(SUM(discount_total), 0) AS discount
                FROM sales
                WHERE status = 'POSTED' AND posted_at::date BETWEEN ? AND ?
                """,
                (rs, rowNum) -> new SalesSummaryResponse(
                        rs.getBigDecimal("total"), rs.getLong("cnt"), rs.getBigDecimal("tax"), rs.getBigDecimal("discount")),
                from,
                to);
    }

    public List<DailySalesPoint> dailySalesTrend(int days) {
        LocalDate from = LocalDate.now().minusDays(days - 1L);
        return jdbcTemplate.query(
                """
                SELECT posted_at::date AS sale_date, SUM(grand_total) AS total
                FROM sales
                WHERE status = 'POSTED' AND posted_at::date >= ?
                GROUP BY sale_date
                ORDER BY sale_date
                """,
                (rs, rowNum) -> new DailySalesPoint(rs.getDate("sale_date").toLocalDate(), rs.getBigDecimal("total")),
                from);
    }

    public List<TopProductResponse> topProducts(LocalDate from, LocalDate to, int limit) {
        return jdbcTemplate.query(
                """
                SELECT si.product_id, p.name, SUM(si.quantity) AS qty, SUM(si.line_total) AS revenue
                FROM sale_items si
                JOIN sales s ON s.id = si.sale_id
                JOIN products p ON p.id = si.product_id
                WHERE s.status = 'POSTED' AND s.posted_at::date BETWEEN ? AND ?
                GROUP BY si.product_id, p.name
                ORDER BY qty DESC
                LIMIT ?
                """,
                (rs, rowNum) -> new TopProductResponse(
                        UUID.fromString(rs.getString("product_id")),
                        rs.getString("name"),
                        rs.getBigDecimal("qty"),
                        rs.getBigDecimal("revenue")),
                from,
                to,
                limit);
    }

    public List<TopCustomerResponse> topCustomers(LocalDate from, LocalDate to, int limit) {
        return jdbcTemplate.query(
                """
                SELECT s.customer_id, c.name, SUM(s.grand_total) AS total
                FROM sales s
                JOIN customers c ON c.id = s.customer_id
                WHERE s.status = 'POSTED' AND s.posted_at::date BETWEEN ? AND ?
                GROUP BY s.customer_id, c.name
                ORDER BY total DESC
                LIMIT ?
                """,
                (rs, rowNum) -> new TopCustomerResponse(
                        UUID.fromString(rs.getString("customer_id")), rs.getString("name"), rs.getBigDecimal("total")),
                from,
                to,
                limit);
    }

    public ReceivablesAgingResponse receivablesAging() {
        LocalDate today = LocalDate.now();
        return jdbcTemplate.queryForObject(
                """
                SELECT
                    COALESCE(SUM(total_amount - amount_paid), 0) AS total_outstanding,
                    COALESCE(SUM(CASE WHEN (?::date - due_date) <= 0 THEN total_amount - amount_paid ELSE 0 END), 0) AS current_bucket,
                    COALESCE(SUM(CASE WHEN (?::date - due_date) BETWEEN 1 AND 30 THEN total_amount - amount_paid ELSE 0 END), 0) AS b_1_30,
                    COALESCE(SUM(CASE WHEN (?::date - due_date) BETWEEN 31 AND 60 THEN total_amount - amount_paid ELSE 0 END), 0) AS b_31_60,
                    COALESCE(SUM(CASE WHEN (?::date - due_date) > 60 THEN total_amount - amount_paid ELSE 0 END), 0) AS b_61_plus
                FROM invoices
                WHERE status IN ('ISSUED', 'PARTIALLY_PAID') AND due_date IS NOT NULL
                """,
                (rs, rowNum) -> new ReceivablesAgingResponse(
                        rs.getBigDecimal("total_outstanding"),
                        rs.getBigDecimal("current_bucket"),
                        rs.getBigDecimal("b_1_30"),
                        rs.getBigDecimal("b_31_60"),
                        rs.getBigDecimal("b_61_plus")),
                today,
                today,
                today,
                today);
    }

    public List<LowStockProductResponse> lowStockProducts(int limit) {
        return jdbcTemplate.query(
                """
                SELECT i.product_id, p.name AS product_name, i.warehouse_id, w.name AS warehouse_name,
                       i.quantity_on_hand, p.min_stock_level
                FROM inventory i
                JOIN products p ON p.id = i.product_id
                JOIN warehouses w ON w.id = i.warehouse_id
                WHERE i.quantity_on_hand <= p.min_stock_level
                ORDER BY i.quantity_on_hand ASC
                LIMIT ?
                """,
                (rs, rowNum) -> new LowStockProductResponse(
                        UUID.fromString(rs.getString("product_id")),
                        rs.getString("product_name"),
                        UUID.fromString(rs.getString("warehouse_id")),
                        rs.getString("warehouse_name"),
                        rs.getBigDecimal("quantity_on_hand"),
                        rs.getBigDecimal("min_stock_level")),
                limit);
    }

    public PaymentCollectionSummaryResponse paymentCollectionSummary(LocalDate from, LocalDate to) {
        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) AS cnt, COALESCE(SUM(amount), 0) AS total
                FROM payments
                WHERE status NOT IN ('REVERSED', 'DRAFT') AND received_at::date BETWEEN ? AND ?
                """,
                (rs, rowNum) -> new PaymentCollectionSummaryResponse(rs.getBigDecimal("total"), rs.getLong("cnt")),
                from,
                to);
    }

    public List<SalesmanLeaderboardResponse> salesmanLeaderboard(LocalDate from, LocalDate to, int limit) {
        return jdbcTemplate.query(
                """
                SELECT s.salesman_id, u.full_name, SUM(s.grand_total) AS total, COUNT(*) AS cnt
                FROM sales s
                JOIN users u ON u.id = s.salesman_id
                WHERE s.status = 'POSTED' AND s.posted_at::date BETWEEN ? AND ?
                GROUP BY s.salesman_id, u.full_name
                ORDER BY total DESC
                LIMIT ?
                """,
                (rs, rowNum) -> new SalesmanLeaderboardResponse(
                        UUID.fromString(rs.getString("salesman_id")),
                        rs.getString("full_name"),
                        rs.getBigDecimal("total"),
                        rs.getLong("cnt")),
                from,
                to,
                limit);
    }

    /**
     * Invoice-level detail report (date range + optional customer/salesman), laid out to match the
     * legacy paper "Daily Report" column-for-column: customer code, invoice number, customer name,
     * line items, payment split (cash/cheque with cheque/bank/voucher detail), and a category ->
     * product quantity breakdown at the bottom (matching the legacy THINNER/TAVITO TOPLAC/AL RAFEEF
     * groupings). Uses the same JdbcTemplate approach as the rest of this class, but needs two
     * queries - one for the header+line-item rows (one row per sale item) and one aggregating
     * payment_allocations per sale - because a single sale can be paid across several
     * cheques/payments and a flat join between items and payments would duplicate line items per
     * payment row.
     */
    public InvoiceReportResponse invoiceReport(LocalDate from, LocalDate to, UUID customerId, UUID salesmanId) {
        StringBuilder itemsSql = new StringBuilder(
                """
                SELECT s.id AS sale_id, inv.invoice_number, s.posted_at, s.discount_total, s.grand_total, s.comments,
                       s.vehicle_no,
                       c.id AS customer_id, c.name AS customer_name, c.customer_code,
                       u.id AS salesman_id, u.full_name AS salesman_name,
                       p.sku, p.name AS product_name, pc.name AS category_name,
                       si.quantity, si.unit_price, si.line_total
                FROM sales s
                JOIN customers c ON c.id = s.customer_id
                JOIN users u ON u.id = s.salesman_id
                JOIN sale_items si ON si.sale_id = s.id
                JOIN products p ON p.id = si.product_id
                LEFT JOIN product_categories pc ON pc.id = p.category_id
                LEFT JOIN invoices inv ON inv.sale_id = s.id
                WHERE s.status = 'POSTED' AND s.posted_at::date BETWEEN ? AND ?
                """);
        List<Object> itemsArgs = new ArrayList<>(List.of(from, to));
        if (customerId != null) {
            itemsSql.append(" AND s.customer_id = ? ");
            itemsArgs.add(customerId);
        }
        if (salesmanId != null) {
            itemsSql.append(" AND s.salesman_id = ? ");
            itemsArgs.add(salesmanId);
        }
        itemsSql.append(" ORDER BY s.posted_at, s.sale_number, si.created_at ");

        Map<UUID, InvoiceEntryAccumulator> accumulators = new LinkedHashMap<>();
        jdbcTemplate.query(
                itemsSql.toString(),
                rs -> {
                    UUID saleId = UUID.fromString(rs.getString("sale_id"));
                    InvoiceEntryAccumulator acc = accumulators.get(saleId);
                    if (acc == null) {
                        acc = new InvoiceEntryAccumulator(
                                saleId,
                                rs.getString("invoice_number"),
                                rs.getTimestamp("posted_at").toInstant(),
                                UUID.fromString(rs.getString("customer_id")),
                                rs.getString("customer_name"),
                                rs.getString("customer_code"),
                                UUID.fromString(rs.getString("salesman_id")),
                                rs.getString("salesman_name"),
                                rs.getString("vehicle_no"),
                                rs.getBigDecimal("discount_total"),
                                rs.getBigDecimal("grand_total"),
                                rs.getString("comments"));
                        accumulators.put(saleId, acc);
                    }
                    acc.items.add(new InvoiceReportLineItemResponse(
                            rs.getString("sku"),
                            rs.getString("product_name"),
                            rs.getString("category_name"),
                            rs.getBigDecimal("quantity"),
                            rs.getBigDecimal("unit_price"),
                            rs.getBigDecimal("line_total")));
                    acc.quantityTotal = acc.quantityTotal.add(rs.getBigDecimal("quantity"));
                },
                itemsArgs.toArray());

        StringBuilder paymentsSql = new StringBuilder(
                """
                SELECT inv.sale_id AS sale_id,
                       COALESCE(SUM(CASE WHEN pa.instrument_type = 'CASH' THEN pa.allocated_amount ELSE 0 END), 0) AS cash_total,
                       COALESCE(SUM(CASE WHEN pa.instrument_type = 'CHEQUE' THEN pa.allocated_amount ELSE 0 END), 0) AS cheque_total,
                       STRING_AGG(DISTINCT pm.payment_number, ', ') AS payment_numbers,
                       STRING_AGG(DISTINCT pa.cheque_number, ', ') FILTER (WHERE pa.cheque_number IS NOT NULL) AS cheque_numbers,
                       STRING_AGG(DISTINCT pa.bank_name, ', ') FILTER (WHERE pa.bank_name IS NOT NULL) AS bank_names,
                       MIN(pa.clearing_date) AS clearing_date
                FROM payment_allocations pa
                JOIN payments pm ON pm.id = pa.payment_id
                JOIN invoices inv ON inv.id = pa.invoice_id
                JOIN sales s ON s.id = inv.sale_id
                WHERE s.status = 'POSTED' AND s.posted_at::date BETWEEN ? AND ?
                  AND pm.status NOT IN ('REVERSED', 'DRAFT')
                """);
        List<Object> paymentsArgs = new ArrayList<>(List.of(from, to));
        if (customerId != null) {
            paymentsSql.append(" AND s.customer_id = ? ");
            paymentsArgs.add(customerId);
        }
        if (salesmanId != null) {
            paymentsSql.append(" AND s.salesman_id = ? ");
            paymentsArgs.add(salesmanId);
        }
        paymentsSql.append(" GROUP BY inv.sale_id ");

        Map<UUID, PaymentAgg> paymentAggs = new HashMap<>();
        jdbcTemplate.query(
                paymentsSql.toString(),
                rs -> {
                    paymentAggs.put(
                            UUID.fromString(rs.getString("sale_id")),
                            new PaymentAgg(
                                    rs.getBigDecimal("cash_total"),
                                    rs.getBigDecimal("cheque_total"),
                                    rs.getString("payment_numbers"),
                                    rs.getString("cheque_numbers"),
                                    rs.getString("bank_names"),
                                    rs.getDate("clearing_date") != null
                                            ? rs.getDate("clearing_date").toLocalDate()
                                            : null));
                },
                paymentsArgs.toArray());

        List<InvoiceReportEntryResponse> entries = new ArrayList<>();
        Map<String, CategoryAccumulator> categoryTotals = new LinkedHashMap<>();
        BigDecimal grandAmount = BigDecimal.ZERO;
        BigDecimal grandDiscount = BigDecimal.ZERO;
        BigDecimal grandCash = BigDecimal.ZERO;
        BigDecimal grandCheque = BigDecimal.ZERO;

        for (InvoiceEntryAccumulator acc : accumulators.values()) {
            PaymentAgg agg = paymentAggs.getOrDefault(acc.saleId, PaymentAgg.EMPTY);
            entries.add(new InvoiceReportEntryResponse(
                    acc.saleId,
                    acc.invoiceNumber,
                    acc.postedAt,
                    acc.customerId,
                    acc.customerName,
                    acc.customerCode,
                    acc.salesmanId,
                    acc.salesmanName,
                    acc.vehicleNo,
                    acc.items,
                    acc.quantityTotal,
                    acc.grandTotal,
                    acc.discountTotal,
                    agg.cashTotal(),
                    agg.chequeTotal(),
                    agg.paymentNumbers(),
                    agg.chequeNumbers(),
                    agg.bankNames(),
                    agg.clearingDate(),
                    acc.remarks));
            grandAmount = grandAmount.add(acc.grandTotal);
            grandDiscount = grandDiscount.add(acc.discountTotal);
            grandCash = grandCash.add(agg.cashTotal());
            grandCheque = grandCheque.add(agg.chequeTotal());
            for (InvoiceReportLineItemResponse item : acc.items) {
                String categoryName = item.categoryName() != null ? item.categoryName() : "Uncategorized";
                CategoryAccumulator catAcc =
                        categoryTotals.computeIfAbsent(categoryName, CategoryAccumulator::new);
                catAcc.totalQty = catAcc.totalQty.add(item.quantity());
                catAcc.productTotals.merge(item.productName(), item.quantity(), BigDecimal::add);
            }
        }

        List<InvoiceReportCategorySummaryResponse> categorySummary = categoryTotals.values().stream()
                .map(cat -> new InvoiceReportCategorySummaryResponse(
                        cat.categoryName,
                        cat.totalQty,
                        cat.productTotals.entrySet().stream()
                                .map(e -> new InvoiceReportProductSummaryResponse(e.getKey(), e.getValue()))
                                .toList()))
                .toList();

        return new InvoiceReportResponse(
                entries, categorySummary, grandAmount, grandDiscount, grandCash, grandCheque);
    }

    /** Mutable header + line-items accumulator while grouping the items query's flat rows by sale. */
    private static final class InvoiceEntryAccumulator {
        private final UUID saleId;
        private final String invoiceNumber;
        private final java.time.Instant postedAt;
        private final UUID customerId;
        private final String customerName;
        private final String customerCode;
        private final UUID salesmanId;
        private final String salesmanName;
        private final String vehicleNo;
        private final BigDecimal discountTotal;
        private final BigDecimal grandTotal;
        private final String remarks;
        private final List<InvoiceReportLineItemResponse> items = new ArrayList<>();
        private BigDecimal quantityTotal = BigDecimal.ZERO;

        private InvoiceEntryAccumulator(
                UUID saleId,
                String invoiceNumber,
                java.time.Instant postedAt,
                UUID customerId,
                String customerName,
                String customerCode,
                UUID salesmanId,
                String salesmanName,
                String vehicleNo,
                BigDecimal discountTotal,
                BigDecimal grandTotal,
                String remarks) {
            this.saleId = saleId;
            this.invoiceNumber = invoiceNumber;
            this.postedAt = postedAt;
            this.customerId = customerId;
            this.customerName = customerName;
            this.customerCode = customerCode;
            this.salesmanId = salesmanId;
            this.salesmanName = salesmanName;
            this.vehicleNo = vehicleNo;
            this.discountTotal = discountTotal;
            this.grandTotal = grandTotal;
            this.remarks = remarks;
        }
    }

    /** Mutable category -> product quantity accumulator for the bottom-of-report summary. */
    private static final class CategoryAccumulator {
        private final String categoryName;
        private final Map<String, BigDecimal> productTotals = new LinkedHashMap<>();
        private BigDecimal totalQty = BigDecimal.ZERO;

        private CategoryAccumulator(String categoryName) {
            this.categoryName = categoryName;
        }
    }

    private record PaymentAgg(
            BigDecimal cashTotal,
            BigDecimal chequeTotal,
            String paymentNumbers,
            String chequeNumbers,
            String bankNames,
            LocalDate clearingDate) {
        private static final PaymentAgg EMPTY =
                new PaymentAgg(BigDecimal.ZERO, BigDecimal.ZERO, null, null, null, null);
    }
}
