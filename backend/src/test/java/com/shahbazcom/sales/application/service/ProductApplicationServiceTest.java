package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.shahbazcom.sales.application.exception.DuplicateResourceException;
import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.Product;
import com.shahbazcom.sales.domain.model.ProductCategory;
import com.shahbazcom.sales.domain.model.enums.ProductStatus;
import com.shahbazcom.sales.domain.repository.ProductCategoryRepository;
import com.shahbazcom.sales.domain.repository.ProductRepository;
import com.shahbazcom.sales.domain.repository.ProductRepositoryCustom;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductApplicationServiceTest {

    @Mock private ProductRepository productRepository;
    @Mock private ProductRepositoryCustom productSearchRepository;
    @Mock private ProductCategoryRepository productCategoryRepository;

    private ProductApplicationService service;

    @BeforeEach
    void setUp() {
        service = new ProductApplicationService(productRepository, productSearchRepository, productCategoryRepository);
    }

    @Test
    void createRejectsADuplicateSku() {
        when(productRepository.existsBySku("SKU-1")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateProductCommand(
                        "SKU-1", null, "Widget", null, null, null, null, null, null, null)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void createRejectsADuplicateBarcode() {
        when(productRepository.existsBySku("SKU-2")).thenReturn(false);
        when(productRepository.existsByBarcode("BC-1")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateProductCommand(
                        "SKU-2", "BC-1", "Widget", null, null, null, null, null, null, null)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void createDefaultsNullPricesToZeroAndUomToEach() {
        when(productRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Product product = service.create(new CreateProductCommand(
                "SKU-3", null, "Widget", null, null, null, null, null, null, null));

        assertThat(product.getPurchasePrice()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(product.getSalePrice()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(product.getUom()).isEqualTo("EACH");
        assertThat(product.getStatus()).isEqualTo(ProductStatus.ACTIVE);
    }

    @Test
    void createResolvesAnExistingCategory() {
        UUID categoryId = UUID.randomUUID();
        ProductCategory category = new ProductCategory();
        when(productCategoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(productRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Product product = service.create(new CreateProductCommand(
                "SKU-4", null, "Widget", null, categoryId, null, null, null, null, null));

        assertThat(product.getCategory()).isSameAs(category);
    }

    @Test
    void createThrowsWhenTheCategoryDoesNotExist() {
        UUID categoryId = UUID.randomUUID();
        when(productCategoryRepository.findById(categoryId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new CreateProductCommand(
                        "SKU-5", null, "Widget", null, categoryId, null, null, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void discontinueThenReactivateRoundTrips() {
        UUID id = UUID.randomUUID();
        Product product = new Product();
        product.setStatus(ProductStatus.ACTIVE);
        when(productRepository.findById(id)).thenReturn(Optional.of(product));
        when(productRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.discontinue(id).getStatus()).isEqualTo(ProductStatus.DISCONTINUED);
        assertThat(service.reactivate(id).getStatus()).isEqualTo(ProductStatus.ACTIVE);
    }
}
