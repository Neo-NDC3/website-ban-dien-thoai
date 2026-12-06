package com.phonestore.admin.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.admin.dto.ActiveRequest;
import com.phonestore.admin.dto.AdminBrandResponse;
import com.phonestore.admin.dto.AdminCategoryResponse;
import com.phonestore.admin.dto.AdminProductResponse;
import com.phonestore.admin.dto.AdminVariantResponse;
import com.phonestore.admin.dto.BrandRequest;
import com.phonestore.admin.dto.CategoryRequest;
import com.phonestore.admin.dto.MonthlyRevenueResponse;
import com.phonestore.admin.dto.ProductRequest;
import com.phonestore.admin.dto.ProductVariantRequest;
import com.phonestore.admin.dto.RevenueReportResponse;
import com.phonestore.catalog.model.Brand;
import com.phonestore.catalog.model.Category;
import com.phonestore.catalog.model.Product;
import com.phonestore.catalog.model.ProductVariant;
import com.phonestore.catalog.repository.BrandRepository;
import com.phonestore.catalog.repository.CategoryRepository;
import com.phonestore.catalog.repository.ProductRepository;
import com.phonestore.catalog.repository.ProductVariantRepository;
import com.phonestore.notification.service.NotificationService;
import com.phonestore.order.dto.OrderResponse;
import com.phonestore.order.model.OrderStatus;
import com.phonestore.order.model.StoreOrder;
import com.phonestore.order.repository.StoreOrderRepository;
import com.phonestore.order.service.OrderCancellationService;
import com.phonestore.order.service.OrderResponseMapper;
import com.phonestore.promotion.service.PromotionService;

@Service
@Transactional(readOnly = true)
public class DefaultAdminService implements AdminService {

    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final StoreOrderRepository orderRepository;
    private final PromotionService promotionService;
    private final OrderCancellationService orderCancellationService;
    private final NotificationService notificationService;

    public DefaultAdminService(
            BrandRepository brandRepository,
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            ProductVariantRepository variantRepository,
            StoreOrderRepository orderRepository,
            PromotionService promotionService,
            OrderCancellationService orderCancellationService) {
        this(
                brandRepository,
                categoryRepository,
                productRepository,
                variantRepository,
                orderRepository,
                promotionService,
                orderCancellationService,
                null);
    }

    @Autowired
    public DefaultAdminService(
            BrandRepository brandRepository,
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            ProductVariantRepository variantRepository,
            StoreOrderRepository orderRepository,
            PromotionService promotionService,
            OrderCancellationService orderCancellationService,
            NotificationService notificationService) {
        this.brandRepository = brandRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.orderRepository = orderRepository;
        this.promotionService = promotionService;
        this.orderCancellationService = orderCancellationService;
        this.notificationService = notificationService;
    }

    @Override
    public List<AdminBrandResponse> getBrands() {
        return brandRepository.findAllByOrderByNameAsc().stream().map(this::toBrandResponse).toList();
    }

    @Override
    @Transactional
    public AdminBrandResponse createBrand(BrandRequest request) {
        String name = request.name().trim();
        String slug = request.slug().trim();
        ensureBrandUnique(name, slug, null);
        return toBrandResponse(brandRepository.save(new Brand(name, slug)));
    }

    @Override
    @Transactional
    public AdminBrandResponse updateBrand(Long id, BrandRequest request) {
        Brand brand = brandRepository.findById(id)
                .orElseThrow(() -> notFound("Brand not found"));
        String name = request.name().trim();
        String slug = request.slug().trim();
        ensureBrandUnique(name, slug, id);
        brand.update(name, slug);
        return toBrandResponse(brand);
    }

    @Override
    @Transactional
    public AdminBrandResponse setBrandActive(Long id, ActiveRequest request) {
        Brand brand = brandRepository.findById(id)
                .orElseThrow(() -> notFound("Brand not found"));
        brand.setActive(request.active());
        return toBrandResponse(brand);
    }

    @Override
    public List<AdminCategoryResponse> getCategories() {
        return categoryRepository.findAllByOrderByNameAsc().stream().map(this::toCategoryResponse).toList();
    }

    @Override
    @Transactional
    public AdminCategoryResponse createCategory(CategoryRequest request) {
        String name = request.name().trim();
        String slug = request.slug().trim();
        ensureCategoryUnique(name, slug, null);
        return toCategoryResponse(categoryRepository.save(new Category(name, slug, request.description())));
    }

    @Override
    @Transactional
    public AdminCategoryResponse updateCategory(Long id, CategoryRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> notFound("Category not found"));
        String name = request.name().trim();
        String slug = request.slug().trim();
        ensureCategoryUnique(name, slug, id);
        category.update(name, slug, request.description());
        return toCategoryResponse(category);
    }

    @Override
    @Transactional
    public AdminCategoryResponse setCategoryActive(Long id, ActiveRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> notFound("Category not found"));
        category.setActive(request.active());
        return toCategoryResponse(category);
    }

    @Override
    public List<AdminProductResponse> getProducts() {
        return productRepository.findAllForAdmin().stream().map(this::toProductResponse).toList();
    }

    @Override
    @Transactional
    public AdminProductResponse createProduct(ProductRequest request) {
        Brand brand = getActiveBrand(request.brandId());
        Category category = getActiveCategory(request.categoryId());
        String slug = request.slug().trim();
        ensureProductSlugUnique(slug, null);
        Product product = new Product(
                request.name().trim(),
                slug,
                clean(request.model()),
                clean(request.description()),
                clean(request.imageUrl()),
                brand,
                category,
                request.productType());
        return toProductResponse(productRepository.save(product));
    }

    @Override
    @Transactional
    public AdminProductResponse updateProduct(Long id, ProductRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> notFound("Product not found"));
        Brand brand = getActiveBrand(request.brandId());
        Category category = getActiveCategory(request.categoryId());
        String slug = request.slug().trim();
        ensureProductSlugUnique(slug, id);
        product.update(
                request.name().trim(),
                slug,
                clean(request.model()),
                clean(request.description()),
                clean(request.imageUrl()),
                brand,
                category,
                request.productType());
        return toProductResponse(product);
    }

    @Override
    @Transactional
    public AdminProductResponse setProductActive(Long id, ActiveRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> notFound("Product not found"));
        product.setActive(request.active());
        return toProductResponse(product);
    }

    @Override
    @Transactional
    public AdminProductResponse addVariant(Long productId, ProductVariantRequest request) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> notFound("Product not found"));
        ensureVariantSkuUnique(request.sku().trim(), null);
        ProductVariant variant = new ProductVariant(
                request.sku().trim(),
                request.color().trim(),
                request.storage().trim(),
                request.price(),
                clean(request.imageUrl()),
                request.stock(),
                product);
        product.addVariant(variant);
        variantRepository.save(variant);
        return toProductResponse(product);
    }

    @Override
    @Transactional
    public AdminProductResponse updateVariant(Long variantId, ProductVariantRequest request) {
        ProductVariant variant = variantRepository.findById(variantId)
                .orElseThrow(() -> notFound("Product variant not found"));
        ensureVariantSkuUnique(request.sku().trim(), variantId);
        variant.update(
                request.sku().trim(),
                request.color().trim(),
                request.storage().trim(),
                request.price(),
                clean(request.imageUrl()),
                request.stock());
        return toProductResponse(variant.getProduct());
    }

    @Override
    @Transactional
    public AdminProductResponse setVariantActive(Long variantId, ActiveRequest request) {
        ProductVariant variant = variantRepository.findById(variantId)
                .orElseThrow(() -> notFound("Product variant not found"));
        variant.setActive(request.active());
        return toProductResponse(variant.getProduct());
    }

    @Override
    public List<OrderResponse> getOrders() {
        return orderRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(OrderResponseMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public OrderResponse updateOrderStatus(Long orderId, OrderStatus nextStatus) {
        StoreOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> notFound("Order not found"));
        OrderStatus currentStatus = order.getStatus();
        if (currentStatus == nextStatus) {
            return OrderResponseMapper.toResponse(order);
        }
        if (nextStatus == OrderStatus.CANCELLED) {
            orderCancellationService.cancel(order);
            notifyOrderStatusChange(order, nextStatus);
            return OrderResponseMapper.toResponse(order);
        }
        if (!order.changeStatus(nextStatus)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Order status cannot change from " + currentStatus + " to " + nextStatus);
        }
        notifyOrderStatusChange(order, nextStatus);
        return OrderResponseMapper.toResponse(order);
    }

    private void notifyOrderStatusChange(StoreOrder order, OrderStatus nextStatus) {
        if (notificationService == null || order.getCustomer() == null) {
            return;
        }
        String statusLabel = switch (nextStatus) {
            case PENDING -> "Chờ xác nhận";
            case CONFIRMED -> "Đã xác nhận";
            case SHIPPED -> "Đang giao hàng";
            case DELIVERED -> "Đã giao hàng";
            case COMPLETED -> "Hoàn thành";
            case CANCELLED -> "Đã hủy";
        };
        notificationService.notifyUser(
                order.getCustomer(),
                "Cập nhật đơn hàng",
                "Đơn " + order.getOrderNumber() + " đã chuyển sang: " + statusLabel + ".",
                "payment",
                "/orders");
    }

    @Override
    public RevenueReportResponse getRevenueReport(int year) {
        List<StoreOrderRepository.MonthlyRevenueProjection> queryResults = orderRepository.findMonthlyRevenue(year);
        Map<Integer, StoreOrderRepository.MonthlyRevenueProjection> byMonth = new HashMap<>();
        queryResults.forEach(result -> byMonth.put(result.getMonthNumber(), result));

        BigDecimal totalRevenue = BigDecimal.ZERO;
        long totalOrders = 0;
        List<MonthlyRevenueResponse> months = new ArrayList<>(12);
        for (int month = 1; month <= 12; month++) {
            StoreOrderRepository.MonthlyRevenueProjection result = byMonth.get(month);
            BigDecimal revenue = result == null ? BigDecimal.ZERO : result.getRevenue();
            long orderCount = result == null ? 0 : result.getOrderCount();
            months.add(new MonthlyRevenueResponse(month, revenue, orderCount));
            totalRevenue = totalRevenue.add(revenue);
            totalOrders += orderCount;
        }
        return new RevenueReportResponse(year, totalRevenue, totalOrders, months);
    }

    private Brand getActiveBrand(Long id) {
        Brand brand = brandRepository.findById(id)
                .orElseThrow(() -> notFound("Brand not found"));
        if (!brand.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Brand is inactive");
        }
        return brand;
    }

    private Category getActiveCategory(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> notFound("Category not found"));
        if (!category.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Category is inactive");
        }
        return category;
    }

    private void ensureBrandUnique(String name, String slug, Long currentId) {
        boolean duplicate = currentId == null
                ? brandRepository.existsByName(name) || brandRepository.existsBySlug(slug)
                : brandRepository.existsByNameAndIdNot(name, currentId)
                        || brandRepository.existsBySlugAndIdNot(slug, currentId);
        if (duplicate) {
            throw duplicate("Brand name or slug already exists");
        }
    }

    private void ensureCategoryUnique(String name, String slug, Long currentId) {
        boolean duplicate = currentId == null
                ? categoryRepository.existsByName(name) || categoryRepository.existsBySlug(slug)
                : categoryRepository.existsByNameAndIdNot(name, currentId)
                        || categoryRepository.existsBySlugAndIdNot(slug, currentId);
        if (duplicate) {
            throw duplicate("Category name or slug already exists");
        }
    }

    private void ensureProductSlugUnique(String slug, Long currentId) {
        boolean duplicate = currentId == null
                ? productRepository.existsBySlug(slug)
                : productRepository.existsBySlugAndIdNot(slug, currentId);
        if (duplicate) {
            throw duplicate("Product slug already exists");
        }
    }

    private void ensureVariantSkuUnique(String sku, Long currentId) {
        boolean duplicate = currentId == null
                ? variantRepository.existsBySku(sku)
                : variantRepository.existsBySkuAndIdNot(sku, currentId);
        if (duplicate) {
            throw duplicate("Product variant SKU already exists");
        }
    }

    private AdminBrandResponse toBrandResponse(Brand brand) {
        return new AdminBrandResponse(brand.getId(), brand.getName(), brand.getSlug(), brand.isActive());
    }

    private AdminCategoryResponse toCategoryResponse(Category category) {
        return new AdminCategoryResponse(
                category.getId(), category.getName(), category.getSlug(), category.getDescription(), category.isActive());
    }

    private AdminProductResponse toProductResponse(Product product) {
        List<AdminVariantResponse> variants = product.getVariants().stream()
                .map(variant -> new AdminVariantResponse(
                        variant.getId(),
                        variant.getSku(),
                        variant.getColor(),
                        variant.getStorage(),
                        variant.getPrice(),
                        variant.getImageUrl(),
                        variant.getStock(),
                        variant.isActive()))
                .toList();
        return new AdminProductResponse(
                product.getId(),
                product.getName(),
                product.getSlug(),
                product.getModel(),
                product.getDescription(),
                product.getImageUrl(),
                product.getProductType(),
                product.getBrand().getId(),
                product.getBrand().getName(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.isActive(),
                variants);
    }

    private String clean(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private ResponseStatusException notFound(String detail) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, detail);
    }

    private ResponseStatusException duplicate(String detail) {
        return new ResponseStatusException(HttpStatus.CONFLICT, detail);
    }
}
