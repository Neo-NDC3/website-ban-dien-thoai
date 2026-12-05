package com.phonestore.catalog.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.domain.Page;

import com.phonestore.catalog.dto.BrandResponse;
import com.phonestore.catalog.dto.CategoryResponse;
import com.phonestore.catalog.dto.PageResponse;
import com.phonestore.catalog.dto.ProductResponse;
import com.phonestore.catalog.model.ProductType;

public interface ProductCatalogService {

    PageResponse<ProductResponse> getProducts(
            String keyword,
            Long brandId,
            Long categoryId,
            ProductType productType,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            int page,
            int size,
            String sort);

    ProductResponse getProduct(Long id);

    List<BrandResponse> getBrands();

    List<CategoryResponse> getCategories();
}
