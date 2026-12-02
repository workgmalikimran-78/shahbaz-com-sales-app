package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.presentation.dto.report.DailySalesPoint;
import com.shahbazcom.sales.presentation.dto.report.LowStockProductResponse;
import com.shahbazcom.sales.presentation.dto.report.PaymentCollectionSummaryResponse;
import com.shahbazcom.sales.presentation.dto.report.ReceivablesAgingResponse;
import com.shahbazcom.sales.presentation.dto.report.SalesSummaryResponse;
import com.shahbazcom.sales.presentation.dto.report.SalesmanLeaderboardResponse;
import com.shahbazcom.sales.presentation.dto.report.TopCustomerResponse;
import com.shahbazcom.sales.presentation.dto.report.TopProductResponse;
import java.time.LocalDate;
import java.util.List;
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
                WHERE status != 'REVERSED' AND received_at::date BETWEEN ? AND ?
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
}
