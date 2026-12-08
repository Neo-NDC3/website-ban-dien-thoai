package com.phonestore.catalog.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.phonestore.catalog.dto.BrandResponse;
import com.phonestore.catalog.dto.CategoryResponse;
import com.phonestore.catalog.dto.PageResponse;
import com.phonestore.catalog.dto.ProductResponse;
import com.phonestore.catalog.model.ProductType;
import com.phonestore.catalog.service.ProductCatalogService;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Validated
@RestController
@RequestMapping("/api")
public class ProductCatalogController {

    private static final CacheControl CATALOG_CACHE = CacheControl.maxAge(20, TimeUnit.SECONDS)
            .cachePublic()
            .staleWhileRevalidate(60, TimeUnit.SECONDS);

    private final ProductCatalogService productCatalogService;

    public ProductCatalogController(ProductCatalogService productCatalogService) {
        this.productCatalogService = productCatalogService;
    }

    @GetMapping("/products")
    public ResponseEntity<PageResponse<ProductResponse>> getProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @Min(1) Long brandId,
            @RequestParam(required = false) @Min(1) Long categoryId,
            @RequestParam(required = false) ProductType productType,
            @RequestParam(required = false) @DecimalMin("0.0") BigDecimal minPrice,
            @RequestParam(required = false) @DecimalMin("0.0") BigDecimal maxPrice,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "12") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "newest") String sort) {
        return ResponseEntity.ok()
                .cacheControl(CATALOG_CACHE)
                .body(productCatalogService.getProducts(
                        keyword, brandId, categoryId, productType, minPrice, maxPrice, page, size, sort));
    }

    @GetMapping("/products/{id}")
    public ProductResponse getProduct(@PathVariable @Min(1) Long id) {
        return productCatalogService.getProduct(id);
    }

    @GetMapping("/brands")
    public ResponseEntity<List<BrandResponse>> getBrands() {
        return ResponseEntity.ok()
                .cacheControl(CATALOG_CACHE)
                .body(productCatalogService.getBrands());
    }

    @GetMapping("/categories")
    public ResponseEntity<List<CategoryResponse>> getCategories() {
        return ResponseEntity.ok()
                .cacheControl(CATALOG_CACHE)
                .body(productCatalogService.getCategories());
    }
}
