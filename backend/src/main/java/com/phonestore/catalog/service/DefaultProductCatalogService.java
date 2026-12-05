package com.phonestore.catalog.service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.catalog.dto.BrandResponse;
import com.phonestore.catalog.dto.CategoryResponse;
import com.phonestore.catalog.dto.PageResponse;
import com.phonestore.catalog.dto.ProductResponse;
import com.phonestore.catalog.dto.ProductVariantResponse;
import com.phonestore.catalog.model.Product;
import com.phonestore.catalog.model.ProductType;
import com.phonestore.catalog.model.ProductVariant;
import com.phonestore.catalog.repository.BrandRepository;
import com.phonestore.catalog.repository.CategoryRepository;
import com.phonestore.catalog.repository.ProductRepository;
import com.phonestore.catalog.repository.ProductSpecifications;

@Service
@Transactional(readOnly = true)
public class DefaultProductCatalogService implements ProductCatalogService {

    private final ProductRepository productRepository;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;

    public DefaultProductCatalogService(
            ProductRepository productRepository,
            BrandRepository brandRepository,
            CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.brandRepository = brandRepository;
        this.categoryRepository = categoryRepository;
    }

    @Override
    public PageResponse<ProductResponse> getProducts(
            String keyword,
            Long brandId,
            Long categoryId,
            ProductType productType,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            int page,
            int size,
            String sort) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "minPrice cannot exceed maxPrice");
        }

        Page<Product> result = productRepository.findAll(
                ProductSpecifications.search(
                        keyword, brandId, categoryId, productType, minPrice, maxPrice, validateSort(sort)),
                PageRequest.of(page, size));
        List<ProductResponse> products = result.getContent().stream()
                .map(product -> toResponse(product, minPrice, maxPrice))
                .toList();

        return new PageResponse<>(
                products,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages());
    }

    @Override
    public ProductResponse getProduct(Long id) {
        Product product = productRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        return toResponse(product, null, null);
    }

    @Override
    public List<BrandResponse> getBrands() {
        return brandRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(brand -> new BrandResponse(brand.getId(), brand.getName(), brand.getSlug()))
                .toList();
    }

    @Override
    public List<CategoryResponse> getCategories() {
        return categoryRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(category -> new CategoryResponse(
                        category.getId(), category.getName(), category.getSlug(), category.getDescription()))
                .toList();
    }

    private ProductResponse toResponse(Product product, BigDecimal minPrice, BigDecimal maxPrice) {
        List<ProductVariantResponse> variants = product.getVariants().stream()
                .filter(ProductVariant::isActive)
                .sorted(Comparator.comparing(ProductVariant::getStorage).thenComparing(ProductVariant::getColor))
                .map(this::toVariantResponse)
                .toList();

        BigDecimal startingPrice = variants.stream()
                .map(ProductVariantResponse::price)
                .filter(price -> minPrice == null || price.compareTo(minPrice) >= 0)
                .filter(price -> maxPrice == null || price.compareTo(maxPrice) <= 0)
                .min(BigDecimal::compareTo)
                .orElse(null);

        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getSlug(),
                product.getModel(),
                product.getDescription(),
                product.getImageUrl(),
                product.getProductType(),
                new BrandResponse(product.getBrand().getId(), product.getBrand().getName(), product.getBrand().getSlug()),
                new CategoryResponse(
                        product.getCategory().getId(),
                        product.getCategory().getName(),
                        product.getCategory().getSlug(),
                        product.getCategory().getDescription()),
                startingPrice,
                variants);
    }

    private ProductVariantResponse toVariantResponse(ProductVariant variant) {
        return new ProductVariantResponse(
                variant.getId(),
                variant.getSku(),
                variant.getColor(),
                variant.getStorage(),
                variant.getPrice(),
                variant.getImageUrl(),
                variant.getStock());
    }

    private String validateSort(String sort) {
        if (!List.of("newest", "price-asc", "price-desc", "name-asc").contains(sort)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported sort option");
        }
        return sort;
    }
}
