package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shahbazcom.sales.domain.model.Warehouse;
import com.shahbazcom.sales.domain.repository.WarehouseRepository;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * SalesApplicationService.postSale relies on exactly one default warehouse existing
 * (findByDefaultWarehouseTrue) - these tests guard the invariant that marking a new warehouse
 * default always unsets any previous one, which a seed migration with a pre-existing default
 * warehouse (V14) made much more likely to actually matter in practice.
 */
@ExtendWith(MockitoExtension.class)
class WarehouseApplicationServiceTest {

    @Mock private WarehouseRepository warehouseRepository;

    private WarehouseApplicationService service;

    @BeforeEach
    void setUp() {
        service = new WarehouseApplicationService(warehouseRepository);
        when(warehouseRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void creatingANewDefaultWarehouseUnsetsThePreviousOne() {
        Warehouse existingDefault = aWarehouse("WH-OLD");
        existingDefault.setDefaultWarehouse(true);
        when(warehouseRepository.existsByCode("WH-NEW")).thenReturn(false);
        when(warehouseRepository.findAllByDefaultWarehouseTrue()).thenReturn(List.of(existingDefault));

        service.create("WH-NEW", "New Warehouse", null, true);

        assertThat(existingDefault.isDefaultWarehouse()).isFalse();
        verify(warehouseRepository).save(existingDefault);
    }

    @Test
    void creatingANonDefaultWarehouseDoesNotTouchExistingDefaults() {
        when(warehouseRepository.existsByCode("WH-NEW")).thenReturn(false);

        service.create("WH-NEW", "New Warehouse", null, false);

        verify(warehouseRepository, never()).findAllByDefaultWarehouseTrue();
    }

    @Test
    void updatingAWarehouseToDefaultUnsetsOthersButNotItself() {
        Warehouse target = aWarehouse("WH-TARGET");
        Warehouse otherDefault = aWarehouse("WH-OTHER");
        otherDefault.setDefaultWarehouse(true);
        when(warehouseRepository.findById(target.getId())).thenReturn(Optional.of(target));
        when(warehouseRepository.findAllByDefaultWarehouseTrue()).thenReturn(List.of(otherDefault));

        service.update(target.getId(), "Target Warehouse", null, true);

        assertThat(otherDefault.isDefaultWarehouse()).isFalse();
        assertThat(target.isDefaultWarehouse()).isTrue();
        ArgumentCaptor<Warehouse> savedCaptor = ArgumentCaptor.forClass(Warehouse.class);
        verify(warehouseRepository, org.mockito.Mockito.times(2)).save(savedCaptor.capture());
        assertThat(savedCaptor.getAllValues()).contains(otherDefault, target);
    }

    @Test
    void updatingAnAlreadyDefaultWarehouseDoesNotUnsetItself() {
        Warehouse target = aWarehouse("WH-TARGET");
        target.setDefaultWarehouse(true);
        when(warehouseRepository.findById(target.getId())).thenReturn(Optional.of(target));
        when(warehouseRepository.findAllByDefaultWarehouseTrue()).thenReturn(List.of(target));

        service.update(target.getId(), "Target Warehouse", null, true);

        assertThat(target.isDefaultWarehouse()).isTrue();
        verify(warehouseRepository, org.mockito.Mockito.times(1)).save(target);
    }

    private Warehouse aWarehouse(String code) {
        Warehouse warehouse = new Warehouse();
        warehouse.setCode(code);
        warehouse.setName(code);
        setId(warehouse, UUID.randomUUID());
        return warehouse;
    }

    private void setId(Warehouse warehouse, UUID id) {
        try {
            Field field = Warehouse.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(warehouse, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
