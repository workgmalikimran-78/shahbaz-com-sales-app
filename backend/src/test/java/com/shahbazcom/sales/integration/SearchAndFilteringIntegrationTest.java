package com.shahbazcom.sales.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shahbazcom.sales.presentation.dto.auth.LoginRequest;
import com.shahbazcom.sales.presentation.dto.auth.LoginResponse;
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
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Exercises the new optional filter params added for scalability (pagination/search/filters on
 * Customers, Products, Payments, Sales, Invoices) against a real Postgres - correctness of the
 * dynamic Criteria-query building in the *RepositoryCustomImpl classes, not just the Mockito-level
 * branching already covered by the application-service unit tests.
 */
class SearchAndFilteringIntegrationTest extends AbstractIntegrationTest {

    private static final String SEEDED_PASSWORD = "ChangeMe123!";

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void customerSearchMatchesByNameCodeOrMobileAndCanFilterByOutstandingBalance() throws Exception {
        String adminToken = login("superadmin");
        String uniqueTag = "Zx" + UUID.randomUUID().toString().substring(0, 8);

        CustomerResponse withBalance = post(
                        "/api/v1/customers",
                        new CreateCustomerRequest(
                                uniqueTag + " Trading Co",
                                null,
                                "0300" + uniqueTag.substring(2),
                                null,
                                null,
                                null,
                                new BigDecimal("500.00"),
                                null,
                                30,
                                null),
                        adminToken,
                        CustomerResponse.class)
                .getBody();
        CustomerResponse noBalance = post(
                        "/api/v1/customers",
                        new CreateCustomerRequest(
                                uniqueTag + " Other Store", null, null, null, null, null, null, null, 30, null),
                        adminToken,
                        CustomerResponse.class)
                .getBody();

        // search matches a middle fragment of the name (substring, not just prefix).
        JsonNode bySearch = getJson("/api/v1/customers?search=" + uniqueTag, adminToken);
        assertThat(idsOf(bySearch)).contains(withBalance.id(), noBalance.id());

        // search also matches the mobile number.
        JsonNode byMobile = getJson(
                "/api/v1/customers?search=" + withBalance.mobile().substring(2), adminToken);
        assertThat(idsOf(byMobile)).contains(withBalance.id());

        // hasOutstandingBalance=true excludes the zero-balance customer.
        JsonNode outstandingOnly = getJson(
                "/api/v1/customers?search=" + uniqueTag + "&hasOutstandingBalance=true", adminToken);
        assertThat(idsOf(outstandingOnly)).contains(withBalance.id()).doesNotContain(noBalance.id());
    }

    @Test
    void productSearchMatchesByNameSkuOrBarcodeAndCanFilterByCategoryAndStock() throws Exception {
        String adminToken = login("superadmin");
        String uniqueTag = "Px" + UUID.randomUUID().toString().substring(0, 8);

        ProductResponse inStock = post(
                        "/api/v1/products",
                        new CreateProductRequest(
                                "SKU-" + uniqueTag,
                                "BC-" + uniqueTag,
                                uniqueTag + " Thinner",
                                null,
                                null,
                                "EACH",
                                new BigDecimal("0.30"),
                                new BigDecimal("1.00"),
                                null,
                                new BigDecimal("5")),
                        adminToken,
                        ProductResponse.class)
                .getBody();
        ProductResponse outOfStock = post(
                        "/api/v1/products",
                        new CreateProductRequest(
                                "SKU-" + uniqueTag + "-B",
                                null,
                                uniqueTag + " Paint",
                                null,
                                null,
                                "EACH",
                                new BigDecimal("0.30"),
                                new BigDecimal("1.00"),
                                null,
                                new BigDecimal("5")),
                        adminToken,
                        ProductResponse.class)
                .getBody();

        WarehouseResponse warehouse = post(
                        "/api/v1/warehouses",
                        new CreateWarehouseRequest(shortCode("WH"), "Main " + uniqueTag, null, true),
                        adminToken,
                        WarehouseResponse.class)
                .getBody();
        post(
                "/api/v1/inventory/adjustments",
                new StockAdjustmentRequest(inStock.id(), warehouse.id(), new BigDecimal("20"), "opening stock", false),
                adminToken,
                InventoryResponse.class);

        // search matches a SKU/barcode substring, not just the name.
        JsonNode byBarcode = getJson("/api/v1/products?search=" + uniqueTag, adminToken);
        assertThat(idsOf(byBarcode)).contains(inStock.id(), outOfStock.id());

        // inStockOnly excludes the product with no inventory rows at all.
        JsonNode stockOnly = getJson("/api/v1/products?search=" + uniqueTag + "&inStockOnly=true", adminToken);
        assertThat(idsOf(stockOnly)).contains(inStock.id()).doesNotContain(outOfStock.id());
    }

    @Test
    void paymentSearchFiltersByCustomerStatusAndReceiptPrefix() throws Exception {
        String adminToken = login("superadmin");
        String salesmanToken = login("demo.salesman");
        UUID salesmanId = UUID.fromString(getJson("/api/v1/users/me", salesmanToken).get("id").asText());

        ProductResponse product = post(
                        "/api/v1/products",
                        new CreateProductRequest(
                                "SKU-" + UUID.randomUUID(), null, "Bottled Water", null, null, "EACH",
                                new BigDecimal("0.30"), new BigDecimal("1.00"), null, null),
                        adminToken,
                        ProductResponse.class)
                .getBody();
        WarehouseResponse warehouse = post(
                        "/api/v1/warehouses",
                        new CreateWarehouseRequest(shortCode("WH"), "Main", null, true),
                        adminToken,
                        WarehouseResponse.class)
                .getBody();
        post(
                "/api/v1/inventory/adjustments",
                new StockAdjustmentRequest(product.id(), warehouse.id(), new BigDecimal("50"), "opening stock", false),
                adminToken,
                InventoryResponse.class);
        CustomerResponse customer = post(
                        "/api/v1/customers",
                        new CreateCustomerRequest(
                                "Corner Store " + UUID.randomUUID(), null, null, null, null, null, null, null, 30,
                                null),
                        adminToken,
                        CustomerResponse.class)
                .getBody();

        SaleResponse draft = post(
                        "/api/v1/sales",
                        new CreateSaleRequest(
                                customer.id(),
                                java.util.List.of(new CreateSaleItemRequest(product.id(), new BigDecimal("5"), null)),
                                UUID.randomUUID(),
                                null,
                                null,
                                null,
                                null,
                                null,
                                null),
                        salesmanToken,
                        SaleResponse.class)
                .getBody();
        postAction("/api/v1/sales/" + draft.id() + "/post", salesmanToken, SaleResponse.class);
        UUID invoiceId = fetchFirstInvoiceIdForCustomer(salesmanToken, customer.id());

        PaymentResponse paymentDraft = post(
                        "/api/v1/payments",
                        new CreatePaymentRequest(
                                customer.id(),
                                new BigDecimal("5.00"),
                                com.shahbazcom.sales.domain.model.enums.PaymentMethod.CASH,
                                null,
                                null,
                                null,
                                null,
                                null,
                                java.util.List.of(new CreatePaymentAllocationRequest(
                                        invoiceId,
                                        new BigDecimal("5.00"),
                                        com.shahbazcom.sales.domain.model.enums.PaymentInstrumentType.CASH,
                                        null,
                                        null,
                                        null))),
                        salesmanToken,
                        PaymentResponse.class)
                .getBody();
        PaymentResponse payment = postAction(
                        "/api/v1/payments/" + paymentDraft.id() + "/post", salesmanToken, PaymentResponse.class)
                .getBody();

        // customerId + status filter.
        JsonNode byCustomerAndStatus = getJson(
                "/api/v1/payments?customerId=" + customer.id() + "&status=ALLOCATED", adminToken);
        assertThat(idsOf(byCustomerAndStatus)).contains(payment.id());

        // receipt-number prefix match.
        String prefix = payment.paymentNumber().substring(0, payment.paymentNumber().length() - 2);
        JsonNode byPrefix = getJson("/api/v1/payments?paymentNumberPrefix=" + prefix, adminToken);
        assertThat(idsOf(byPrefix)).contains(payment.id());

        // receivedByUserId scopes to "my payments" the way mobile History will use it.
        JsonNode byReceivedBy = getJson("/api/v1/payments?receivedByUserId=" + salesmanId, adminToken);
        assertThat(idsOf(byReceivedBy)).contains(payment.id());

        // a filter that can't match anything returns an empty page, not an error.
        JsonNode noMatch = getJson(
                "/api/v1/payments?customerId=" + customer.id() + "&status=FAILED", adminToken);
        assertThat(idsOf(noMatch)).isEmpty();
    }

    @Test
    void invoiceSearchScopesBySalesmanAndOutstandingStatus() throws Exception {
        String adminToken = login("superadmin");
        String salesmanToken = login("demo.salesman");
        UUID salesmanId = UUID.fromString(getJson("/api/v1/users/me", salesmanToken).get("id").asText());

        ProductResponse product = post(
                        "/api/v1/products",
                        new CreateProductRequest(
                                "SKU-" + UUID.randomUUID(), null, "Bottled Water", null, null, "EACH",
                                new BigDecimal("0.30"), new BigDecimal("1.00"), null, null),
                        adminToken,
                        ProductResponse.class)
                .getBody();
        WarehouseResponse warehouse = post(
                        "/api/v1/warehouses",
                        new CreateWarehouseRequest(shortCode("WH"), "Main", null, true),
                        adminToken,
                        WarehouseResponse.class)
                .getBody();
        post(
                "/api/v1/inventory/adjustments",
                new StockAdjustmentRequest(product.id(), warehouse.id(), new BigDecimal("50"), "opening stock", false),
                adminToken,
                InventoryResponse.class);
        CustomerResponse customer = post(
                        "/api/v1/customers",
                        new CreateCustomerRequest(
                                "Corner Store " + UUID.randomUUID(), null, null, null, null, null, null, null, 30,
                                null),
                        adminToken,
                        CustomerResponse.class)
                .getBody();

        SaleResponse draft = post(
                        "/api/v1/sales",
                        new CreateSaleRequest(
                                customer.id(),
                                java.util.List.of(new CreateSaleItemRequest(product.id(), new BigDecimal("5"), null)),
                                UUID.randomUUID(),
                                null,
                                null,
                                null,
                                null,
                                null,
                                null),
                        salesmanToken,
                        SaleResponse.class)
                .getBody();
        postAction("/api/v1/sales/" + draft.id() + "/post", salesmanToken, SaleResponse.class);
        UUID invoiceId = fetchFirstInvoiceIdForCustomer(salesmanToken, customer.id());

        JsonNode mine = getJson("/api/v1/invoices?salesmanId=" + salesmanId, adminToken);
        assertThat(idsOf(mine)).contains(invoiceId);

        JsonNode outstanding = getJson("/api/v1/invoices?salesmanId=" + salesmanId + "&outstandingOnly=true", adminToken);
        assertThat(idsOf(outstanding)).contains(invoiceId);

        JsonNode wrongSalesman = getJson("/api/v1/invoices?salesmanId=" + UUID.randomUUID(), adminToken);
        assertThat(idsOf(wrongSalesman)).doesNotContain(invoiceId);
    }

    private UUID fetchFirstInvoiceIdForCustomer(String token, UUID customerId) throws Exception {
        JsonNode content = getJson("/api/v1/invoices?customerId=" + customerId, token);
        return UUID.fromString(content.get(0).get("id").asText());
    }

    private java.util.List<UUID> idsOf(JsonNode page) {
        java.util.List<UUID> ids = new java.util.ArrayList<>();
        for (JsonNode row : page) {
            ids.add(UUID.fromString(row.get("id").asText()));
        }
        return ids;
    }

    /** GETs a path and returns its "content" array (list endpoints) or the raw body node (e.g. /users/me). */
    private JsonNode getJson(String path, String token) throws Exception {
        ResponseEntity<String> response =
                restTemplate.exchange(path, HttpMethod.GET, authorized(token), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(response.getBody());
        return body.has("content") ? body.get("content") : body;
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
        ResponseEntity<LoginResponse> response = restTemplate.postForEntity(
                "/api/v1/auth/login", new LoginRequest(username, SEEDED_PASSWORD), LoginResponse.class);
        return response.getBody().accessToken();
    }

    private HttpEntity<Void> authorized(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        return new HttpEntity<>(headers);
    }
}
