package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shahbazcom.sales.application.exception.InsufficientStockException;
import com.shahbazcom.sales.application.exception.InvalidSaleStateException;
import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.model.Inventory;
import com.shahbazcom.sales.domain.model.Product;
import com.shahbazcom.sales.domain.model.Sale;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.Warehouse;
import com.shahbazcom.sales.domain.model.enums.SaleStatus;
import com.shahbazcom.sales.domain.repository.CustomerLedgerRepository;
import com.shahbazcom.sales.domain.repository.CustomerRepository;
import com.shahbazcom.sales.domain.repository.InventoryRepository;
import com.shahbazcom.sales.domain.repository.InvoiceRepository;
import com.shahbazcom.sales.domain.repository.OutboxEventRepository;
import com.shahbazcom.sales.domain.repository.ProductRepository;
import com.shahbazcom.sales.domain.repository.SaleRepository;
import com.shahbazcom.sales.domain.repository.SaleRepositoryCustom;
import com.shahbazcom.sales.domain.repository.StockMovementRepository;
import com.shahbazcom.sales.domain.repository.UserRepository;
import com.shahbazcom.sales.domain.repository.WarehouseRepository;
import com.shahbazcom.sales.domain.service.SalesNumberGenerator;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.AuditorAware;

@ExtendWith(MockitoExtension.class)
class SalesApplicationServiceTest {

    @Mock private SaleRepository saleRepository;
    @Mock private SaleRepositoryCustom saleSearchRepository;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProductRepository productRepository;
    @Mock private WarehouseRepository warehouseRepository;
    @Mock private InventoryRepository inventoryRepository;
    @Mock private StockMovementRepository stockMovementRepository;
    @Mock private CustomerLedgerRepository customerLedgerRepository;
    @Mock private OutboxEventRepository outboxEventRepository;
    @Mock private SalesNumberGenerator salesNumberGenerator;
    @Mock private AuditorAware<UUID> auditorAware;
    @Mock private org.springframework.context.ApplicationEventPublisher eventPublisher;

    private SalesApplicationService service;
    private UUID customerId;
    private UUID salesmanId;
    private UUID productId;

    @BeforeEach
    void setUp() {
        service = new SalesApplicationService(
                saleRepository,
                saleSearchRepository,
                invoiceRepository,
                customerRepository,
                userRepository,
                productRepository,
                warehouseRepository,
                inventoryRepository,
                stockMovementRepository,
                customerLedgerRepository,
                outboxEventRepository,
                salesNumberGenerator,
                auditorAware,
                new com.fasterxml.jackson.databind.ObjectMapper(),
                eventPublisher);
        customerId = UUID.randomUUID();
        salesmanId = UUID.randomUUID();
        productId = UUID.randomUUID();
        lenient().when(auditorAware.getCurrentAuditor()).thenReturn(Optional.empty());
    }

    @Test
    void createDraftResolvesPriceAndTaxServerSideFromTheProductCatalog() {
        Customer customer = new Customer();
        User salesman = new User();
        Product product = productWithPricing("10.00", "5.00"); // sale price 10.00, 5% tax

        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));
        when(userRepository.findById(salesmanId)).thenReturn(Optional.of(salesman));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(saleRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Sale sale = service.createDraft(new CreateSaleCommand(
                customerId,
                salesmanId,
                List.of(new CreateSaleItemCommand(productId, new BigDecimal("2"), null)),
                null,
                null,
                null,
                null,
                null,
                null,
                null));

        // 2 units @ 10.00 = 20.00 subtotal, 5% tax = 1.00, grand total 21.00 - entirely
        // server-computed, the command carried no price at all.
        assertThat(sale.getSubtotal()).isEqualByComparingTo("20.00");
        assertThat(sale.getTaxTotal()).isEqualByComparingTo("1.00");
        assertThat(sale.getGrandTotal()).isEqualByComparingTo("21.00");
        assertThat(sale.getStatus()).isEqualTo(SaleStatus.DRAFT);
    }

    @Test
    void createDraftAddsCartageOnTopOfSubtotalDiscountAndTax() {
        Customer customer = new Customer();
        User salesman = new User();
        Product product = productWithPricing("10.00", "0");

        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));
        when(userRepository.findById(salesmanId)).thenReturn(Optional.of(salesman));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(saleRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Sale sale = service.createDraft(new CreateSaleCommand(
                customerId,
                salesmanId,
                List.of(new CreateSaleItemCommand(productId, new BigDecimal("2"), null)),
                null,
                null,
                null,
                "JZ-8850",
                "REF-001",
                new BigDecimal("5.00"),
                null));

        // 2 units @ 10.00 = 20.00 subtotal, no tax/discount, + 5.00 cartage = 25.00 grand total.
        assertThat(sale.getSubtotal()).isEqualByComparingTo("20.00");
        assertThat(sale.getCartageAmount()).isEqualByComparingTo("5.00");
        assertThat(sale.getGrandTotal()).isEqualByComparingTo("25.00");
        assertThat(sale.getVehicleNo()).isEqualTo("JZ-8850");
        assertThat(sale.getReferenceNo()).isEqualTo("REF-001");
    }

    @Test
    void createDraftPreservesTheOfflineClientTransactionIdAndOriginalTimestamp() {
        Customer customer = new Customer();
        User salesman = new User();
        Product product = productWithPricing("10.00", "0");
        UUID clientTransactionId = UUID.randomUUID();
        java.time.Instant originalCreatedAt = java.time.Instant.parse("2026-01-01T00:00:00Z");

        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));
        when(userRepository.findById(salesmanId)).thenReturn(Optional.of(salesman));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(saleRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Sale sale = service.createDraft(new CreateSaleCommand(
                customerId,
                salesmanId,
                List.of(new CreateSaleItemCommand(productId, new BigDecimal("1"), null)),
                null,
                clientTransactionId,
                originalCreatedAt,
                null,
                null,
                null,
                null));

        // These two fields only matter for Phase 6 (offline sync) - this is the regression
        // guard that they actually reach the persisted Sale, not just the DTO/command.
        assertThat(sale.getClientTransactionId()).isEqualTo(clientTransactionId);
        assertThat(sale.getOriginalCreatedAt()).isEqualTo(originalCreatedAt);
    }

    @Test
    void createDraftIsIdempotentOnAMatchingKey() {
        UUID idempotencyKey = UUID.randomUUID();
        Sale existing = new Sale();
        when(saleRepository.findByIdempotencyKey(idempotencyKey)).thenReturn(Optional.of(existing));

        Sale result = service.createDraft(
                new CreateSaleCommand(
                        customerId, salesmanId, List.of(), idempotencyKey, null, null, null, null, null, null));

        assertThat(result).isSameAs(existing);
        verify(customerRepository, never()).findById(any());
    }

    @Test
    void updateDraftReplacesLineItemsAndRecomputesTotals() {
        UUID saleId = UUID.randomUUID();
        Sale sale = draftSaleWithOneItem(); // 2 units @ 10.00 = 20.00
        Customer customer = sale.getCustomer();
        setId(customer, customerId);
        UUID otherProductId = UUID.randomUUID();
        Product otherProduct = productWithPricing("50.00", "10.00");

        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));
        when(productRepository.findById(otherProductId)).thenReturn(Optional.of(otherProduct));
        when(saleRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Sale updated = service.updateDraft(
                saleId,
                new CreateSaleCommand(
                        customerId,
                        salesmanId,
                        List.of(new CreateSaleItemCommand(otherProductId, new BigDecimal("3"), null)),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null));

        // Old line item is gone, replaced entirely: 3 units @ 50.00 = 150.00, 10% tax = 15.00.
        assertThat(updated.getItems()).hasSize(1);
        assertThat(updated.getSubtotal()).isEqualByComparingTo("150.00");
        assertThat(updated.getTaxTotal()).isEqualByComparingTo("15.00");
        assertThat(updated.getGrandTotal()).isEqualByComparingTo("165.00");
        assertThat(updated.getStatus()).isEqualTo(SaleStatus.DRAFT);
    }

    @Test
    void updateDraftOnAPostedSaleIsRejected() {
        UUID saleId = UUID.randomUUID();
        Sale sale = new Sale();
        sale.setStatus(SaleStatus.POSTED);
        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));

        var command = new CreateSaleCommand(
                customerId, salesmanId, List.of(), null, null, null, null, null, null, null);

        assertThatThrownBy(() -> service.updateDraft(saleId, command)).isInstanceOf(InvalidSaleStateException.class);
    }

    @Test
    void deleteDraftOnAPostedSaleIsRejected() {
        UUID saleId = UUID.randomUUID();
        Sale sale = new Sale();
        sale.setStatus(SaleStatus.POSTED);
        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));

        assertThatThrownBy(() -> service.deleteDraft(saleId)).isInstanceOf(InvalidSaleStateException.class);
    }

    @Test
    void deleteDraftRemovesTheDraft() {
        UUID saleId = UUID.randomUUID();
        Sale sale = new Sale();
        sale.setStatus(SaleStatus.DRAFT);
        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));

        service.deleteDraft(saleId);

        verify(saleRepository).deleteById(saleId);
    }

    @Test
    void postSaleRejectsAnAlreadyPostedSale() {
        UUID saleId = UUID.randomUUID();
        Sale sale = new Sale();
        sale.setStatus(SaleStatus.POSTED);
        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));

        assertThatThrownBy(() -> service.postSale(saleId)).isInstanceOf(InvalidSaleStateException.class);
    }

    @Test
    void postSaleRequiresADefaultWarehouse() {
        UUID saleId = UUID.randomUUID();
        Sale sale = draftSaleWithOneItem();
        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));
        when(warehouseRepository.findByDefaultWarehouseTrue()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.postSale(saleId)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void postSaleRejectsWhenStockIsInsufficient() {
        UUID saleId = UUID.randomUUID();
        Sale sale = draftSaleWithOneItem();
        Warehouse warehouse = new Warehouse();
        Inventory inventory = new Inventory();
        inventory.setQuantityOnHand(new BigDecimal("1")); // sale wants 2

        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));
        when(warehouseRepository.findByDefaultWarehouseTrue()).thenReturn(Optional.of(warehouse));
        when(inventoryRepository.findByProductIdAndWarehouseId(any(), any())).thenReturn(Optional.of(inventory));

        assertThatThrownBy(() -> service.postSale(saleId)).isInstanceOf(InsufficientStockException.class);
        verify(saleRepository, never()).save(any());
    }

    @Test
    void postSaleDecrementsStockGeneratesNumbersAndUpdatesTheCustomerLedger() {
        UUID saleId = UUID.randomUUID();
        Sale sale = draftSaleWithOneItem();
        Customer customer = sale.getCustomer();
        customer.setOutstandingBalance(new BigDecimal("50.00"));
        Warehouse warehouse = new Warehouse();
        Inventory inventory = new Inventory();
        inventory.setQuantityOnHand(new BigDecimal("10"));

        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));
        when(warehouseRepository.findByDefaultWarehouseTrue()).thenReturn(Optional.of(warehouse));
        when(inventoryRepository.findByProductIdAndWarehouseId(any(), any())).thenReturn(Optional.of(inventory));
        when(saleRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(salesNumberGenerator.nextSaleNumber()).thenReturn("SALE-000001");
        when(salesNumberGenerator.nextInvoiceNumber()).thenReturn("INV-000001");

        Sale result = service.postSale(saleId);

        assertThat(result.getStatus()).isEqualTo(SaleStatus.POSTED);
        assertThat(result.getSaleNumber()).isEqualTo("SALE-000001");
        assertThat(result.getPostedAt()).isNotNull();
        assertThat(inventory.getQuantityOnHand()).isEqualByComparingTo("8"); // 10 - 2
        assertThat(customer.getOutstandingBalance()).isEqualByComparingTo(
                new BigDecimal("50.00").add(sale.getGrandTotal()));

        verify(stockMovementRepository).save(any());
        verify(invoiceRepository).save(any());
        verify(customerLedgerRepository).save(any());
    }

    private Product productWithPricing(String salePrice, String taxRatePercent) {
        Product product = new Product();
        product.setSalePrice(new BigDecimal(salePrice));
        product.setTaxRatePercent(new BigDecimal(taxRatePercent));
        return product;
    }

    private Sale draftSaleWithOneItem() {
        Customer customer = new Customer();
        customer.setPaymentTermsDays(30);
        customer.setOutstandingBalance(BigDecimal.ZERO);

        Product product = productWithPricing("10.00", "0");
        setId(product, productId);

        Sale sale = new Sale();
        sale.setCustomer(customer);
        sale.setStatus(SaleStatus.DRAFT);
        sale.setGrandTotal(new BigDecimal("20.00"));

        com.shahbazcom.sales.domain.model.SaleItem item = new com.shahbazcom.sales.domain.model.SaleItem();
        item.setProduct(product);
        item.setQuantity(new BigDecimal("2"));
        item.setUnitPrice(new BigDecimal("10.00"));
        item.setLineTotal(new BigDecimal("20.00"));
        sale.addItem(item);

        return sale;
    }

    private void setId(Object entity, UUID id) {
        try {
            var field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
