package com.shahbazcom.sales.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.shahbazcom.sales.domain.model.enums.PaymentInstrumentType;
import com.shahbazcom.sales.domain.model.enums.PaymentMethod;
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
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Mirrors InvoiceDocumentsIntegrationTest: proves the payment /pdf and /receipt endpoints work
 * against a real HTTP round-trip and real Postgres. Unlike posting a sale, posting a payment does
 * not queue an outbox event (PaymentReceivedEvent only drives the realtime websocket listener,
 * see RealtimeNotificationListener), so there's nothing outbox-shaped to assert here.
 */
class PaymentDocumentsIntegrationTest extends AbstractIntegrationTest {

    private static final String SEEDED_PASSWORD = "ChangeMe123!";

    @Test
    void postingAPaymentProducesADownloadablePdfAndReceipt() {
        String adminToken = login("superadmin");

        ProductResponse product = post(
                        "/api/v1/products",
                        new CreateProductRequest(
                                "SKU-" + UUID.randomUUID(), null, "Receipt Paper", null, null, "EACH",
                                new BigDecimal("1.00"), new BigDecimal("2.00"), new BigDecimal("10"), null),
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
                new StockAdjustmentRequest(product.id(), warehouse.id(), new BigDecimal("20"), "opening stock", false),
                adminToken,
                InventoryResponse.class);

        CustomerResponse customer = post(
                        "/api/v1/customers",
                        new CreateCustomerRequest(
                                "Document Test Store " + UUID.randomUUID(), null, null, null, "test@example.com", null,
                                null, null, 30, null),
                        adminToken,
                        CustomerResponse.class)
                .getBody();

        String salesmanToken = login("demo.salesman");
        SaleResponse draft = post(
                        "/api/v1/sales",
                        new CreateSaleRequest(
                                customer.id(), List.of(new CreateSaleItemRequest(product.id(), new BigDecimal("2"), null)),
                                null, null, null, null, null, null, null),
                        salesmanToken,
                        SaleResponse.class)
                .getBody();
        SaleResponse posted =
                postAction("/api/v1/sales/" + draft.id() + "/post", salesmanToken, SaleResponse.class).getBody();

        UUID invoiceId = fetchFirstInvoiceIdForCustomer(salesmanToken, customer.id());
        BigDecimal paymentAmount = posted.grandTotal(); // 2 units @ 2.00 + 10% tax = 4.40

        ResponseEntity<PaymentResponse> createResponse = post(
                "/api/v1/payments",
                new CreatePaymentRequest(
                        customer.id(),
                        paymentAmount,
                        PaymentMethod.CASH,
                        null,
                        null,
                        null,
                        null,
                        null,
                        List.of(new CreatePaymentAllocationRequest(
                                invoiceId, paymentAmount, PaymentInstrumentType.CASH, null, null, null))),
                salesmanToken,
                PaymentResponse.class);
        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        PaymentResponse paymentDraft = createResponse.getBody();
        assertThat(paymentDraft.id()).isNotNull();

        ResponseEntity<PaymentResponse> postResponse = postAction(
                "/api/v1/payments/" + paymentDraft.id() + "/post", salesmanToken, PaymentResponse.class);
        assertThat(postResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        PaymentResponse payment = postResponse.getBody();
        assertThat(payment.id()).isNotNull();

        ResponseEntity<byte[]> pdfResponse = restTemplate.exchange(
                "/api/v1/payments/" + payment.id() + "/pdf", HttpMethod.GET, authorized(salesmanToken), byte[].class);
        assertThat(pdfResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(pdfResponse.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(new String(pdfResponse.getBody(), 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        ResponseEntity<byte[]> receiptResponse = restTemplate.exchange(
                "/api/v1/payments/" + payment.id() + "/receipt", HttpMethod.GET, authorized(salesmanToken), byte[].class);
        assertThat(receiptResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(receiptResponse.getBody()[0]).isEqualTo((byte) 0x1B); // ESC @ init command
        assertThat(receiptResponse.getBody()[1]).isEqualTo((byte) 0x40);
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
