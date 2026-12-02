package com.shahbazcom.sales.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.shahbazcom.sales.presentation.dto.auth.LoginRequest;
import com.shahbazcom.sales.presentation.dto.auth.LoginResponse;
import com.shahbazcom.sales.presentation.dto.customer.CreateCustomerRequest;
import com.shahbazcom.sales.presentation.dto.customer.CustomerResponse;
import com.shahbazcom.sales.presentation.dto.inventory.InventoryResponse;
import com.shahbazcom.sales.presentation.dto.inventory.StockAdjustmentRequest;
import com.shahbazcom.sales.presentation.dto.product.CreateProductCategoryRequest;
import com.shahbazcom.sales.presentation.dto.product.CreateProductRequest;
import com.shahbazcom.sales.presentation.dto.product.ProductCategoryResponse;
import com.shahbazcom.sales.presentation.dto.product.ProductResponse;
import com.shahbazcom.sales.presentation.dto.warehouse.CreateWarehouseRequest;
import com.shahbazcom.sales.presentation.dto.warehouse.WarehouseResponse;
import com.shahbazcom.sales.support.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Exercises Phase 2's customer/product/category/warehouse/inventory CRUD and stock
 * adjustment end to end against a real Postgres, and confirms the seeded permission matrix
 * (see V8 migration) is actually enforced: SALESMAN can register customers but not touch
 * the product catalog or inventory.
 */
class CatalogAndInventoryIntegrationTest extends AbstractIntegrationTest {

    private static final String SEEDED_PASSWORD = "ChangeMe123!";

    @Test
    void superAdminCanManageTheFullCatalogAndAdjustStock() {
        String token = login("superadmin");

        ResponseEntity<ProductCategoryResponse> categoryResponse = post(
                "/api/v1/product-categories",
                new CreateProductCategoryRequest("Beverages-" + UUID.randomUUID(), null),
                token,
                ProductCategoryResponse.class);
        assertThat(categoryResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID categoryId = categoryResponse.getBody().id();

        ResponseEntity<ProductResponse> productResponse = post(
                "/api/v1/products",
                new CreateProductRequest(
                        "SKU-" + UUID.randomUUID(),
                        null,
                        "Sparkling Water",
                        "500ml bottle",
                        categoryId,
                        "EACH",
                        new BigDecimal("0.50"),
                        new BigDecimal("1.20"),
                        new BigDecimal("5"),
                        new BigDecimal("10")),
                token,
                ProductResponse.class);
        assertThat(productResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID productId = productResponse.getBody().id();
        assertThat(productResponse.getBody().categoryName()).startsWith("Beverages-");

        ResponseEntity<WarehouseResponse> warehouseResponse = post(
                "/api/v1/warehouses",
                new CreateWarehouseRequest(shortCode("WH"), "Main Warehouse", "123 Dock Rd", true),
                token,
                WarehouseResponse.class);
        assertThat(warehouseResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID warehouseId = warehouseResponse.getBody().id();

        ResponseEntity<InventoryResponse> adjustResponse = post(
                "/api/v1/inventory/adjustments",
                new StockAdjustmentRequest(productId, warehouseId, new BigDecimal("100"), "opening stock", false),
                token,
                InventoryResponse.class);
        assertThat(adjustResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(adjustResponse.getBody().quantityOnHand()).isEqualByComparingTo("100");

        // decrementing below zero without allowNegative must be rejected
        ResponseEntity<String> overdraw = post(
                "/api/v1/inventory/adjustments",
                new StockAdjustmentRequest(productId, warehouseId, new BigDecimal("-500"), "oversell", false),
                token,
                String.class);
        assertThat(overdraw.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // Listing (not just adjusting) must also work: list endpoints load entities fresh via
        // a repository query rather than reusing an already-in-hand managed instance, which is
        // exactly the path that surfaces a LazyInitializationException if an association isn't
        // fetched eagerly (open-in-view is disabled) - this regressed once during manual testing.
        ResponseEntity<String> inventoryList = restTemplate.exchange(
                "/api/v1/inventory", HttpMethod.GET, authorized(token), String.class);
        assertThat(inventoryList.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(inventoryList.getBody()).contains("Sparkling Water");

        ResponseEntity<String> productList = restTemplate.exchange(
                "/api/v1/products", HttpMethod.GET, authorized(token), String.class);
        assertThat(productList.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(productList.getBody()).contains("Beverages-");

        // A customer with a non-null assigned salesman, listed back, exercises the same
        // eager-fetch requirement for Customer.assignedSalesman.
        UUID salesmanId = loginFull("demo.salesman").getBody().user().id();
        ResponseEntity<CustomerResponse> customerWithSalesman = post(
                "/api/v1/customers",
                new CreateCustomerRequest(
                        "Assigned Customer " + UUID.randomUUID(), null, null, null, null, null, null, null, 0,
                        salesmanId),
                token,
                CustomerResponse.class);
        assertThat(customerWithSalesman.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(customerWithSalesman.getBody().assignedSalesmanName()).isEqualTo("Demo Salesman");

        ResponseEntity<String> customerList = restTemplate.exchange(
                "/api/v1/customers", HttpMethod.GET, authorized(token), String.class);
        assertThat(customerList.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(customerList.getBody()).contains("Demo Salesman");
    }

    @Test
    void salesmanCanRegisterACustomerButCannotTouchTheProductCatalog() {
        String token = login("demo.salesman");

        ResponseEntity<CustomerResponse> customerResponse = post(
                "/api/v1/customers",
                new CreateCustomerRequest(
                        "Field Customer " + UUID.randomUUID(),
                        "Contact Person",
                        "+15550001234",
                        null,
                        null,
                        null,
                        null,
                        new BigDecimal("500"),
                        30,
                        null),
                token,
                CustomerResponse.class);
        assertThat(customerResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(customerResponse.getBody().customerCode()).startsWith("CUST-");

        ResponseEntity<String> createProductAttempt = post(
                "/api/v1/products",
                new CreateProductRequest(
                        "SKU-" + UUID.randomUUID(), null, "Unauthorized Product", null, null, null, null, null,
                        null, null),
                token,
                String.class);
        assertThat(createProductAttempt.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        ResponseEntity<String> listProducts = restTemplate.exchange(
                "/api/v1/products", HttpMethod.GET, authorized(token), String.class);
        assertThat(listProducts.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private String shortCode(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private <T> ResponseEntity<T> post(String path, Object body, String token, Class<T> responseType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return restTemplate.exchange(path, HttpMethod.POST, new HttpEntity<>(body, headers), responseType);
    }

    private ResponseEntity<LoginResponse> loginFull(String username) {
        return restTemplate.postForEntity(
                "/api/v1/auth/login", new LoginRequest(username, SEEDED_PASSWORD), LoginResponse.class);
    }

    private String login(String username) {
        return loginFull(username).getBody().accessToken();
    }

    private HttpEntity<Void> authorized(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        return new HttpEntity<>(headers);
    }
}
