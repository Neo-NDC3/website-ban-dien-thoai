package com.phonestore.admin.service;

import java.util.List;

import com.phonestore.admin.dto.ActiveRequest;
import com.phonestore.admin.dto.AdminBrandResponse;
import com.phonestore.admin.dto.AdminCategoryResponse;
import com.phonestore.admin.dto.AdminProductResponse;
import com.phonestore.admin.dto.BrandRequest;
import com.phonestore.admin.dto.CategoryRequest;
import com.phonestore.admin.dto.MonthlyRevenueResponse;
import com.phonestore.admin.dto.ProductRequest;
import com.phonestore.admin.dto.ProductVariantRequest;
import com.phonestore.admin.dto.RevenueReportResponse;
import com.phonestore.order.dto.OrderResponse;
import com.phonestore.order.model.OrderStatus;

public interface AdminService {

    List<AdminBrandResponse> getBrands();

    AdminBrandResponse createBrand(BrandRequest request);

    AdminBrandResponse updateBrand(Long id, BrandRequest request);

    AdminBrandResponse setBrandActive(Long id, ActiveRequest request);

    List<AdminCategoryResponse> getCategories();

    AdminCategoryResponse createCategory(CategoryRequest request);

    AdminCategoryResponse updateCategory(Long id, CategoryRequest request);

    AdminCategoryResponse setCategoryActive(Long id, ActiveRequest request);

    List<AdminProductResponse> getProducts();

    AdminProductResponse createProduct(ProductRequest request);

    AdminProductResponse updateProduct(Long id, ProductRequest request);

    AdminProductResponse setProductActive(Long id, ActiveRequest request);

    AdminProductResponse addVariant(Long productId, ProductVariantRequest request);

    AdminProductResponse updateVariant(Long variantId, ProductVariantRequest request);

    AdminProductResponse setVariantActive(Long variantId, ActiveRequest request);

    List<OrderResponse> getOrders();

    OrderResponse updateOrderStatus(Long orderId, OrderStatus nextStatus);

    RevenueReportResponse getRevenueReport(int year);
}
