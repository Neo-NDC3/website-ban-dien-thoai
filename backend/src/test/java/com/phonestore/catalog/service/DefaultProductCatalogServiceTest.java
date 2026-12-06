package com.phonestore.catalog.service;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.catalog.model.Brand;
import com.phonestore.catalog.model.Category;
import com.phonestore.catalog.model.Product;
import com.phonestore.catalog.model.ProductType;
import com.phonestore.catalog.model.ProductVariant;
import com.phonestore.catalog.repository.BrandRepository;
import com.phonestore.catalog.repository.CategoryRepository;
import com.phonestore.catalog.repository.ProductRepository;
import com.phonestore.catalog.repository.ProductReviewRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultProductCatalogServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private BrandRepository brandRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProductReviewRepository productReviewRepository;

    @Test
    void rejectsInvertedPriceRangeBeforeQueryingRepository() {
        var service = new DefaultProductCatalogService(
                productRepository, brandRepository, categoryRepository, productReviewRepository);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getProducts(null, null, null, null,
                        new BigDecimal("2000000"), new BigDecimal("1000000"), 0, 12, "newest"));

        assertEquals(400, exception.getStatusCode().value());
        verifyNoInteractions(productRepository);
    }

    @Test
    void rejectsUnsupportedSortBeforeQueryingRepository() {
        var service = new DefaultProductCatalogService(
                productRepository, brandRepository, categoryRepository, productReviewRepository);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getProducts(null, null, null, null, null, null, 0, 12, "random"));

        assertEquals(400, exception.getStatusCode().value());
        verifyNoInteractions(productRepository);
    }

    @Test
    void filteredProductsShowTheLowestPriceInsideTheSelectedRange() {
        Brand brand = new Brand("Test Brand", "test-brand");
        Category category = new Category("Test Category", "test-category", null);
        Product product = new Product(
                "Test Accessory", "test-accessory", null, null, null, brand, category, ProductType.ACCESSORY);
        product.addVariant(new ProductVariant(
                "TEST-SKU-LOW", "Black", "128GB", new BigDecimal("900.00"), null, 3, product));
        product.addVariant(new ProductVariant(
                "TEST-SKU-MATCH", "Silver", "256GB", new BigDecimal("1500.00"), null, 2, product));
        when(productRepository.findAll(
                org.mockito.ArgumentMatchers.<Specification<Product>>any(),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(product), PageRequest.of(0, 12), 1));
        var service = new DefaultProductCatalogService(
                productRepository, brandRepository, categoryRepository, productReviewRepository);

        var result = service.getProducts(
                null, null, null, ProductType.ACCESSORY,
                new BigDecimal("1000.00"), new BigDecimal("2000.00"), 0, 12, "price-asc");

        assertEquals(new BigDecimal("1500.00"), result.content().get(0).startingPrice());
        assertEquals(2, result.content().get(0).variants().size());
        assertEquals(ProductType.ACCESSORY, result.content().get(0).productType());
    }
}
