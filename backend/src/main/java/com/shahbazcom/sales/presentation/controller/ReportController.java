package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.ReportingApplicationService;
import com.shahbazcom.sales.presentation.dto.report.DailySalesPoint;
import com.shahbazcom.sales.presentation.dto.report.InvoiceReportResponse;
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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Real KPI/report data backed by Group D tables - see docs/IMPLEMENTATION_PLAN.md Phase 8. */
@RestController
@RequestMapping("/api/v1/reports")
@PreAuthorize("hasAuthority('REPORT:READ')")
public class ReportController {

    private final ReportingApplicationService reportingApplicationService;

    public ReportController(ReportingApplicationService reportingApplicationService) {
        this.reportingApplicationService = reportingApplicationService;
    }

    @GetMapping("/sales-summary")
    public SalesSummaryResponse salesSummary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportingApplicationService.salesSummary(from, to);
    }

    @GetMapping("/sales-trend")
    public List<DailySalesPoint> salesTrend(@RequestParam(defaultValue = "30") int days) {
        return reportingApplicationService.dailySalesTrend(days);
    }

    @GetMapping("/top-products")
    public List<TopProductResponse> topProducts(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "10") int limit) {
        return reportingApplicationService.topProducts(from, to, limit);
    }

    @GetMapping("/top-customers")
    public List<TopCustomerResponse> topCustomers(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "10") int limit) {
        return reportingApplicationService.topCustomers(from, to, limit);
    }

    @GetMapping("/receivables-aging")
    public ReceivablesAgingResponse receivablesAging() {
        return reportingApplicationService.receivablesAging();
    }

    @GetMapping("/low-stock")
    public List<LowStockProductResponse> lowStock(@RequestParam(defaultValue = "20") int limit) {
        return reportingApplicationService.lowStockProducts(limit);
    }

    @GetMapping("/payment-collection")
    public PaymentCollectionSummaryResponse paymentCollection(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportingApplicationService.paymentCollectionSummary(from, to);
    }

    @GetMapping("/salesman-leaderboard")
    public List<SalesmanLeaderboardResponse> salesmanLeaderboard(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "10") int limit) {
        return reportingApplicationService.salesmanLeaderboard(from, to, limit);
    }

    @GetMapping("/invoice-report")
    public InvoiceReportResponse invoiceReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID customerId,
            @RequestParam(required = false) UUID salesmanId) {
        return reportingApplicationService.invoiceReport(from, to, customerId, salesmanId);
    }
}
