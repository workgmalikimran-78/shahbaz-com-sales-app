package com.shahbazcom.sales.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.shahbazcom.sales.application.service.ReportingApplicationService;
import com.shahbazcom.sales.presentation.dto.customer.CreateCustomerRequest;
import com.shahbazcom.sales.presentation.dto.customer.CustomerResponse;
import com.shahbazcom.sales.presentation.dto.inventory.InventoryResponse;
import com.shahbazcom.sales.presentation.dto.inventory.StockAdjustmentRequest;
import com.shahbazcom.sales.presentation.dto.payment.CreatePaymentAllocationRequest;
import com.shahbazcom.sales.presentation.dto.payment.CreatePaymentRequest;
import com.shahbazcom.sales.presentation.dto.payment.PaymentResponse;
import com.shahbazcom.sales.presentation.dto.product.CreateProductRequest;
import com.shahbazcom.sales.presentation.dto.product.ProductResponse;
import com.shahbazcom.sales.presentation.dto.sales.CreateSaleItemRequest;
import com.shahbazcom.sales.presentation.dto.sales.CreateSaleRequest;
import com.shahbazcom.sales.presentation.dto.sales.SaleResponse;
import com.shahbazcom.sales.presentation.dto.warehouse.CreateWarehouseRequest;
import com.shahbazcom.sales.presentation.dto.warehouse.WarehouseResponse;
import com.shahbazcom.sales.support.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

/**
 * Proves the JdbcTemplate-based aggregate queries in ReportingApplicationService actually return
 * correct numbers against real data created through the normal HTTP sales/payment workflow -
 * not fabricated rows inserted directly into the database, since the whole point is to verify
 * these reports agree with what the rest of the system actually persisted.
 */
class ReportingIntegrationTest extends AbstractIntegrationTest {

    private static final String SEEDED_PASSWORD = "ChangeMe123!";

    @Autowired
    private ReportingApplicationService reportingApplicationService;

    @Test
    void reportsReflectARealPostedSaleAndPartialPayment() {
        String adminToken = login("superadmin");

        ProductResponse wellStockedProduct = createProduct(adminToken, "Bottled Water", "1.00", "0", "5");
        ProductResponse lowStockProduct = createProduct(adminToken, "Scarce Widget", "5.00", "0", "10");

        WarehouseResponse warehouse = post(
                        "/api/v1/warehouses",
                        new CreateWarehouseRequest(shortCode("WH"), "Main", null, true),
                        adminToken,
                        WarehouseResponse.class)
                .getBody();

        adjustStock(adminToken, wellStockedProduct.id(), warehouse.id(), "50");
        adjustStock(adminToken, lowStockProduct.id(), warehouse.id(), "3"); // below its min-stock-level of 10

        CustomerResponse customer = post(
                        "/api/v1/customers",
                        new CreateCustomerRequest(
                                "Reporting Test Store " + UUID.randomUUID(), null, null, null, null, null, null, null,
                                30, null),
                        adminToken,
                        CustomerResponse.class)
                .getBody();

        String salesmanToken = login("demo.salesman");
        SaleResponse draft = post(
                        "/api/v1/sales",
                        new CreateSaleRequest(
                                customer.id(),
                                List.of(
                                        new CreateSaleItemRequest(wellStockedProduct.id(), new BigDecimal("10"), null),
                                        new CreateSaleItemRequest(lowStockProduct.id(), new BigDecimal("1"), null)),
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null),
                        salesmanToken,
                        SaleResponse.class)
                .getBody();
        SaleResponse posted =
                postAction("/api/v1/sales/" + draft.id() + "/post", salesmanToken, SaleResponse.class).getBody();

        UUID invoiceId = fetchFirstInvoiceIdForCustomer(salesmanToken, customer.id());
        BigDecimal partialPayment = posted.grandTotal().subtract(new BigDecimal("1.00"));
        PaymentResponse paymentDraft = post(
                        "/api/v1/payments",
                        new CreatePaymentRequest(
                                customer.id(),
                                partialPayment,
                                com.shahbazcom.sales.domain.model.enums.PaymentMethod.CASH,
                                null,
                                null,
                                null,
                                null,
                                null,
                                List.of(new CreatePaymentAllocationRequest(
                                        invoiceId,
                                        partialPayment,
                                        com.shahbazcom.sales.domain.model.enums.PaymentInstrumentType.CASH,
                                        null,
                                        null,
                                        null))),
                        salesmanToken,
                        PaymentResponse.class)
                .getBody();
        // Reporting counts a payment once it's posted, not merely drafted.
        postAction("/api/v1/payments/" + paymentDraft.id() + "/post", salesmanToken, PaymentResponse.class);

        LocalDate today = LocalDate.now();

        var salesSummary = reportingApplicationService.salesSummary(today, today);
        assertThat(salesSummary.saleCount()).isGreaterThanOrEqualTo(1);
        assertThat(salesSummary.totalSales()).isGreaterThanOrEqualTo(posted.grandTotal());

        var trend = reportingApplicationService.dailySalesTrend(1);
        assertThat(trend).anyMatch(point -> point.date().equals(today));

        var topProducts = reportingApplicationService.topProducts(today, today, 10);
        assertThat(topProducts).anyMatch(p -> p.productName().equals("Bottled Water"));

        var topCustomers = reportingApplicationService.topCustomers(today, today, 10);
        assertThat(topCustomers).anyMatch(c -> c.customerId().equals(customer.id()));

        var leaderboard = reportingApplicationService.salesmanLeaderboard(today, today, 10);
        assertThat(leaderboard).anyMatch(l -> l.salesmanName().equals("Demo Salesman"));

        var paymentCollection = reportingApplicationService.paymentCollectionSummary(today, today);
        assertThat(paymentCollection.totalCollected()).isGreaterThanOrEqualTo(partialPayment);

        var receivables = reportingApplicationService.receivablesAging();
        assertThat(receivables.totalOutstanding()).isGreaterThanOrEqualTo(new BigDecimal("1.00"));

        var lowStock = reportingApplicationService.lowStockProducts(50);
        assertThat(lowStock).anyMatch(p -> p.productName().equals("Scarce Widget"));
    }

    private ProductResponse createProduct(
            String token, String name, String salePrice, String taxRate, String minStockLevel) {
        return post(
                        "/api/v1/products",
                        new CreateProductRequest(
                                "SKU-" + UUID.randomUUID(),
                                null,
                                name,
                                null,
                                null,
                                "EACH",
                                new BigDecimal("1.00"),
                                new BigDecimal(salePrice),
                                new BigDecimal(taxRate),
                                new BigDecimal(minStockLevel)),
                        token,
                        ProductResponse.class)
                .getBody();
    }

    private void adjustStock(String token, UUID productId, UUID warehouseId, String quantity) {
        post(
                "/api/v1/inventory/adjustments",
                new StockAdjustmentRequest(productId, warehouseId, new BigDecimal(quantity), "opening stock", false),
                token,
                InventoryResponse.class);
    }

    private UUID fetchFirstInvoiceIdForCustomer(String token, UUID customerId) {
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/v1/invoices?customerId=" + customerId, HttpMethod.GET, authorized(token), String.class);
        try {
            com.fasterxml.jackson.databind.JsonNode content =
                    new com.fasterxml.jackson.databind.ObjectMapper().readTree(response.getBody()).get("content");
            return UUID.fromString(content.get(0).get("id").asText());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String shortCode(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private <T> ResponseEntity<T> post(String path, Object body, String token, Class<T> responseType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return restTemplate.exchange(path, HttpMethod.POST, new HttpEntity<>(body, headers), responseType);
    }

    private <T> ResponseEntity<T> postAction(String path, String token, Class<T> responseType) {
        return restTemplate.exchange(path, HttpMethod.POST, authorized(token), responseType);
    }

    private String login(String username) {
        ResponseEntity<com.shahbazcom.sales.presentation.dto.auth.LoginResponse> response = restTemplate.postForEntity(
                "/api/v1/auth/login",
                new com.shahbazcom.sales.presentation.dto.auth.LoginRequest(username, SEEDED_PASSWORD),
                com.shahbazcom.sales.presentation.dto.auth.LoginResponse.class);
        return response.getBody().accessToken();
    }

    private HttpEntity<Void> authorized(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        return new HttpEntity<>(headers);
    }
}
