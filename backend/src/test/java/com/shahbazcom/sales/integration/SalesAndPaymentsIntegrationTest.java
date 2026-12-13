package com.shahbazcom.sales.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shahbazcom.sales.domain.model.enums.PaymentInstrumentType;
import com.shahbazcom.sales.domain.model.enums.PaymentMethod;
import com.shahbazcom.sales.presentation.dto.auth.LoginRequest;
import com.shahbazcom.sales.presentation.dto.auth.LoginResponse;
import com.shahbazcom.sales.presentation.dto.customer.CreateCustomerRequest;
import com.shahbazcom.sales.presentation.dto.customer.CustomerResponse;
import com.shahbazcom.sales.presentation.dto.inventory.InventoryResponse;
import com.shahbazcom.sales.presentation.dto.inventory.StockAdjustmentRequest;
import com.shahbazcom.sales.presentation.dto.invoice.InvoiceResponse;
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
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Exercises the Phase 5 critical transaction workflow end to end against a real Postgres:
 * draft a sale -> post it (server-priced, stock decremented, invoice + ledger debit created)
 * -> collect a payment allocated to that invoice (ledger credit, invoice PAID). Runs entirely
 * as the seeded SALESMAN account to also confirm the permission matrix actually allows the
 * field-sales workflow end to end, not just individual calls.
 */
class SalesAndPaymentsIntegrationTest extends AbstractIntegrationTest {

    private static final String SEEDED_PASSWORD = "ChangeMe123!";

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void salesmanCanPostASaleAndCollectPaymentAgainstTheInvoice() throws Exception {
        String adminToken = login("superadmin");

        // Admin sets up catalog/stock first (Phase 2 scope, reused as test fixtures).
        ProductResponse product = post(
                        "/api/v1/products",
                        new CreateProductRequest(
                                "SKU-" + UUID.randomUUID(),
                                null,
                                "Bottled Water",
                                null,
                                null,
                                "EACH",
                                new BigDecimal("0.30"),
                                new BigDecimal("1.00"),
                                new BigDecimal("10"),
                                null),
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
                                "Corner Store " + UUID.randomUUID(), null, null, null, null, null, null, null, 30, null),
                        adminToken,
                        CustomerResponse.class)
                .getBody();

        // Now the salesman does the actual sales workflow.
        String salesmanToken = login("demo.salesman");

        ResponseEntity<SaleResponse> draftResponse = post(
                "/api/v1/sales",
                new CreateSaleRequest(
                        customer.id(),
                        List.of(new CreateSaleItemRequest(product.id(), new BigDecimal("10"), null)),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null),
                salesmanToken,
                SaleResponse.class);
        assertThat(draftResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        SaleResponse draft = draftResponse.getBody();
        // 10 units @ 1.00 = 10.00, 10% tax = 1.00, grand total 11.00 - entirely server-computed.
        assertThat(draft.grandTotal()).isEqualByComparingTo("11.00");
        assertThat(draft.status()).isEqualTo("DRAFT");

        ResponseEntity<SaleResponse> postResponse =
                postAction("/api/v1/sales/" + draft.id() + "/post", salesmanToken, SaleResponse.class);
        assertThat(postResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        SaleResponse posted = postResponse.getBody();
        assertThat(posted.status()).isEqualTo("POSTED");
        assertThat(posted.saleNumber()).startsWith("SALE-");

        // Stock was decremented by the posted quantity.
        ResponseEntity<InventoryResponse[]> inventoryAfterSale = restTemplate.exchange(
                "/api/v1/inventory/by-product/" + product.id(),
                HttpMethod.GET,
                authorized(salesmanToken),
                InventoryResponse[].class);
        assertThat(inventoryAfterSale.getBody()[0].quantityOnHand()).isEqualByComparingTo("40");

        // An invoice was generated with the authoritative, server-assigned number.
        UUID invoiceId = fetchFirstInvoiceIdForCustomer(salesmanToken, customer.id());
        ResponseEntity<InvoiceResponse> invoiceResponse = restTemplate.exchange(
                "/api/v1/invoices/" + invoiceId, HttpMethod.GET, authorized(salesmanToken), InvoiceResponse.class);
        assertThat(invoiceResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        InvoiceResponse invoice = invoiceResponse.getBody();
        assertThat(invoice.totalAmount()).isEqualByComparingTo("11.00");
        assertThat(invoice.status()).isEqualTo("ISSUED");

        // Customer ledger got a DEBIT entry for the invoice.
        ResponseEntity<String> ledgerAfterSale = restTemplate.exchange(
                "/api/v1/customers/" + customer.id() + "/ledger",
                HttpMethod.GET,
                authorized(salesmanToken),
                String.class);
        assertThat(ledgerAfterSale.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ledgerAfterSale.getBody()).contains("\"entryType\":\"DEBIT\"");

        // Drafting a payment collection slip does not move the invoice/ledger yet.
        ResponseEntity<PaymentResponse> paymentResponse = post(
                "/api/v1/payments",
                new CreatePaymentRequest(
                        customer.id(),
                        new BigDecimal("11.00"),
                        PaymentMethod.CASH,
                        null,
                        null,
                        null,
                        null,
                        null,
                        List.of(new CreatePaymentAllocationRequest(
                                invoiceId, new BigDecimal("11.00"), PaymentInstrumentType.CASH, null, null, null))),
                salesmanToken,
                PaymentResponse.class);
        assertThat(paymentResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(paymentResponse.getBody().status()).isEqualTo("DRAFT");
        assertThat(paymentResponse.getBody().paymentNumber()).startsWith("PMT-");

        // Posting the draft is what actually settles the invoice and ledger.
        ResponseEntity<PaymentResponse> postedPaymentResponse = postAction(
                "/api/v1/payments/" + paymentResponse.getBody().id() + "/post", salesmanToken, PaymentResponse.class);
        assertThat(postedPaymentResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(postedPaymentResponse.getBody().status()).isEqualTo("ALLOCATED");

        ResponseEntity<InvoiceResponse> invoiceAfterPayment = restTemplate.exchange(
                "/api/v1/invoices/" + invoiceId, HttpMethod.GET, authorized(salesmanToken), InvoiceResponse.class);
        assertThat(invoiceAfterPayment.getBody().status()).isEqualTo("PAID");
        assertThat(invoiceAfterPayment.getBody().balanceDue()).isEqualByComparingTo("0.00");

        // Customer's outstanding balance is back to zero (invoiced 11.00, then paid 11.00).
        ResponseEntity<CustomerResponse> customerAfterPayment = restTemplate.exchange(
                "/api/v1/customers/" + customer.id(),
                HttpMethod.GET,
                authorized(salesmanToken),
                CustomerResponse.class);
        assertThat(customerAfterPayment.getBody().outstandingBalance()).isEqualByComparingTo("0.00");
    }

    private UUID fetchFirstInvoiceIdForCustomer(String token, UUID customerId) throws Exception {
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/v1/invoices?customerId=" + customerId, HttpMethod.GET, authorized(token), String.class);
        JsonNode content = objectMapper.readTree(response.getBody()).get("content");
        return UUID.fromString(content.get(0).get("id").asText());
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
