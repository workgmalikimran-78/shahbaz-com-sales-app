package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shahbazcom.sales.application.exception.InsufficientStockException;
import com.shahbazcom.sales.domain.model.Inventory;
import com.shahbazcom.sales.domain.model.Product;
import com.shahbazcom.sales.domain.model.StockMovement;
import com.shahbazcom.sales.domain.model.Warehouse;
import com.shahbazcom.sales.domain.model.enums.StockMovementType;
import com.shahbazcom.sales.domain.repository.InventoryRepository;
import com.shahbazcom.sales.domain.repository.ProductRepository;
import com.shahbazcom.sales.domain.repository.StockMovementRepository;
import com.shahbazcom.sales.domain.repository.WarehouseRepository;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.AuditorAware;

@ExtendWith(MockitoExtension.class)
class InventoryApplicationServiceTest {

    @Mock private InventoryRepository inventoryRepository;
    @Mock private StockMovementRepository stockMovementRepository;
    @Mock private ProductRepository productRepository;
    @Mock private WarehouseRepository warehouseRepository;
    @Mock private AuditorAware<UUID> auditorAware;

    private InventoryApplicationService service;
    private UUID productId;
    private UUID warehouseId;

    @BeforeEach
    void setUp() {
        service = new InventoryApplicationService(
                inventoryRepository, stockMovementRepository, productRepository, warehouseRepository, auditorAware);
        productId = UUID.randomUUID();
        warehouseId = UUID.randomUUID();
        when(productRepository.findById(productId)).thenReturn(Optional.of(new Product()));
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.of(new Warehouse()));
        lenient().when(auditorAware.getCurrentAuditor()).thenReturn(Optional.empty());
    }

    @Test
    void firstAdjustmentCreatesTheInventoryRowStartingFromZero() {
        when(inventoryRepository.findByProductIdAndWarehouseId(productId, warehouseId))
                .thenReturn(Optional.empty());
        when(inventoryRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Inventory result = service.adjustStock(productId, warehouseId, new BigDecimal("10"), "opening stock", false);

        assertThat(result.getQuantityOnHand()).isEqualByComparingTo("10");

        ArgumentCaptor<StockMovement> captor = ArgumentCaptor.forClass(StockMovement.class);
        verify(stockMovementRepository).save(captor.capture());
        assertThat(captor.getValue().getMovementType()).isEqualTo(StockMovementType.ADJUSTMENT);
        assertThat(captor.getValue().getQuantity()).isEqualByComparingTo("10");
    }

    @Test
    void subsequentAdjustmentAddsToExistingQuantity() {
        Inventory existing = new Inventory();
        existing.setQuantityOnHand(new BigDecimal("10"));
        when(inventoryRepository.findByProductIdAndWarehouseId(productId, warehouseId))
                .thenReturn(Optional.of(existing));
        when(inventoryRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Inventory result = service.adjustStock(productId, warehouseId, new BigDecimal("-3"), "sale-like decrement", false);

        assertThat(result.getQuantityOnHand()).isEqualByComparingTo("7");
    }

    @Test
    void rejectsANegativeResultByDefault() {
        Inventory existing = new Inventory();
        existing.setQuantityOnHand(new BigDecimal("5"));
        when(inventoryRepository.findByProductIdAndWarehouseId(productId, warehouseId))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.adjustStock(productId, warehouseId, new BigDecimal("-10"), null, false))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void allowsANegativeResultWhenExplicitlyPermitted() {
        Inventory existing = new Inventory();
        existing.setQuantityOnHand(new BigDecimal("5"));
        when(inventoryRepository.findByProductIdAndWarehouseId(productId, warehouseId))
                .thenReturn(Optional.of(existing));
        when(inventoryRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Inventory result = service.adjustStock(productId, warehouseId, new BigDecimal("-10"), null, true);

        assertThat(result.getQuantityOnHand()).isEqualByComparingTo("-5");
    }
}
