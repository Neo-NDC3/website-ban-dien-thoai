package com.phonestore.admin.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.phonestore.admin.dto.ActiveRequest;
import com.phonestore.admin.dto.AdminBrandResponse;
import com.phonestore.admin.dto.AdminCategoryResponse;
import com.phonestore.admin.dto.AdminProductResponse;
import com.phonestore.admin.dto.BrandRequest;
import com.phonestore.admin.dto.CategoryRequest;
import com.phonestore.admin.dto.OrderStatusRequest;
import com.phonestore.admin.dto.ProductRequest;
import com.phonestore.admin.dto.ProductVariantRequest;
import com.phonestore.admin.dto.RevenueReportResponse;
import com.phonestore.admin.service.AdminService;
import com.phonestore.admin.service.ProductImageStorageService;
import com.phonestore.order.dto.OrderResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Validated
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final ProductImageStorageService imageStorage;

    public AdminController(AdminService adminService, ProductImageStorageService imageStorage) {
        this.adminService = adminService;
        this.imageStorage = imageStorage;
    }

    @GetMapping("/brands")
    public List<AdminBrandResponse> getBrands() {
        return adminService.getBrands();
    }

    @PostMapping("/brands")
    public ResponseEntity<AdminBrandResponse> createBrand(@Valid @RequestBody BrandRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createBrand(request));
    }

    @PutMapping("/brands/{id}")
    public AdminBrandResponse updateBrand(@PathVariable Long id, @Valid @RequestBody BrandRequest request) {
        return adminService.updateBrand(id, request);
    }

    @PatchMapping("/brands/{id}/active")
    public AdminBrandResponse setBrandActive(@PathVariable Long id, @Valid @RequestBody ActiveRequest request) {
        return adminService.setBrandActive(id, request);
    }

    @GetMapping("/categories")
    public List<AdminCategoryResponse> getCategories() {
        return adminService.getCategories();
    }

    @PostMapping("/categories")
    public ResponseEntity<AdminCategoryResponse> createCategory(@Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createCategory(request));
    }

    @PutMapping("/categories/{id}")
    public AdminCategoryResponse updateCategory(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        return adminService.updateCategory(id, request);
    }

    @PatchMapping("/categories/{id}/active")
    public AdminCategoryResponse setCategoryActive(@PathVariable Long id, @Valid @RequestBody ActiveRequest request) {
        return adminService.setCategoryActive(id, request);
    }

    @GetMapping("/products")
    public List<AdminProductResponse> getProducts() {
        return adminService.getProducts();
    }

    @PostMapping("/products")
    public ResponseEntity<AdminProductResponse> createProduct(@Valid @RequestBody ProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createProduct(request));
    }

    @PostMapping(path = "/products", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AdminProductResponse> createProductWithImage(
            @RequestPart("product") @Valid ProductRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image) {
        if (image == null || image.isEmpty()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createProduct(request));
        }

        ProductImageStorageService.StoredImage storedImage = imageStorage.store(image);
        ProductRequest requestWithImage = new ProductRequest(
                request.name(),
                request.slug(),
                request.model(),
                request.description(),
                storedImage.imageUrl(),
                request.brandId(),
                request.categoryId(),
                request.productType());
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createProduct(requestWithImage));
        } catch (RuntimeException exception) {
            try {
                imageStorage.delete(storedImage);
            } catch (java.io.IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }

    @PutMapping("/products/{id}")
    public AdminProductResponse updateProduct(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return adminService.updateProduct(id, request);
    }

    @PutMapping(path = "/products/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminProductResponse updateProductWithImage(
            @PathVariable Long id,
            @RequestPart("product") @Valid ProductRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image) {
        if (image == null || image.isEmpty()) {
            return adminService.updateProduct(id, request);
        }

        ProductImageStorageService.StoredImage storedImage = imageStorage.store(image);
        ProductRequest requestWithImage = new ProductRequest(
                request.name(),
                request.slug(),
                request.model(),
                request.description(),
                storedImage.imageUrl(),
                request.brandId(),
                request.categoryId(),
                request.productType());
        try {
            return adminService.updateProduct(id, requestWithImage);
        } catch (RuntimeException exception) {
            try {
                imageStorage.delete(storedImage);
            } catch (java.io.IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }

    @PatchMapping("/products/{id}/active")
    public AdminProductResponse setProductActive(@PathVariable Long id, @Valid @RequestBody ActiveRequest request) {
        return adminService.setProductActive(id, request);
    }

    @PostMapping(path = "/uploads/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadImage(@RequestPart("image") MultipartFile image) {
        ProductImageStorageService.StoredImage storedImage = imageStorage.store(image);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("imageUrl", storedImage.imageUrl()));
    }

    @PostMapping("/products/{productId}/variants")
    public ResponseEntity<AdminProductResponse> addVariant(
            @PathVariable Long productId,
            @Valid @RequestBody ProductVariantRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.addVariant(productId, request));
    }

    @PutMapping("/variants/{variantId}")
    public AdminProductResponse updateVariant(
            @PathVariable Long variantId,
            @Valid @RequestBody ProductVariantRequest request) {
        return adminService.updateVariant(variantId, request);
    }

    @PatchMapping("/variants/{variantId}/active")
    public AdminProductResponse setVariantActive(
            @PathVariable Long variantId,
            @Valid @RequestBody ActiveRequest request) {
        return adminService.setVariantActive(variantId, request);
    }

    @GetMapping("/orders")
    public List<OrderResponse> getOrders() {
        return adminService.getOrders();
    }

    @PatchMapping("/orders/{orderId}/status")
    public OrderResponse updateOrderStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody OrderStatusRequest request) {
        return adminService.updateOrderStatus(orderId, request.status());
    }

    @GetMapping("/stats/revenue")
    public RevenueReportResponse getRevenueReport(
            @RequestParam @Min(2000) @Max(2100) int year) {
        return adminService.getRevenueReport(year);
    }
}
