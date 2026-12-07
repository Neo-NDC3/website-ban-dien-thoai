package com.phonestore.order.service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.repository.AccountUserRepository;
import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.catalog.model.ProductVariant;
import com.phonestore.notification.service.NotificationService;
import com.phonestore.order.dto.CreateCounterSaleRequest;
import com.phonestore.order.dto.CreateOrderItemRequest;
import com.phonestore.order.dto.CreateOrderRequest;
import com.phonestore.order.dto.OrderResponse;
import com.phonestore.order.model.CounterPaymentMethod;
import com.phonestore.order.model.OrderChannel;
import com.phonestore.order.model.OrderStatus;
import com.phonestore.order.model.PaymentMethod;
import com.phonestore.order.model.StoreOrder;
import com.phonestore.order.model.StoreOrderItem;
import com.phonestore.order.repository.ProductVariantOrderRepository;
import com.phonestore.order.repository.StoreOrderRepository;
import com.phonestore.promotion.model.Promotion;
import com.phonestore.promotion.service.PromotionConsumption;
import com.phonestore.promotion.service.PromotionService;

@Service
public class DefaultOrderService implements OrderService {

    private final AccountUserRepository accountUserRepository;
    private final ProductVariantOrderRepository productVariantRepository;
    private final StoreOrderRepository storeOrderRepository;
    private final PromotionService promotionService;
    private final OrderCancellationService orderCancellationService;
    private final NotificationService notificationService;

    public DefaultOrderService(
            AccountUserRepository accountUserRepository,
            ProductVariantOrderRepository productVariantRepository,
            StoreOrderRepository storeOrderRepository,
            PromotionService promotionService,
            OrderCancellationService orderCancellationService) {
        this(
                accountUserRepository,
                productVariantRepository,
                storeOrderRepository,
                promotionService,
                orderCancellationService,
                null);
    }

    @Autowired
    public DefaultOrderService(
            AccountUserRepository accountUserRepository,
            ProductVariantOrderRepository productVariantRepository,
            StoreOrderRepository storeOrderRepository,
            PromotionService promotionService,
            OrderCancellationService orderCancellationService,
            NotificationService notificationService) {
        this.accountUserRepository = accountUserRepository;
        this.productVariantRepository = productVariantRepository;
        this.storeOrderRepository = storeOrderRepository;
        this.promotionService = promotionService;
        this.orderCancellationService = orderCancellationService;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional
    public OrderResponse createOrder(String customerEmail, CreateOrderRequest request) {
        Set<Long> requestedIds = uniqueVariantIds(request.items());
        var customer = accountUserRepository.findByEmailIgnoreCase(customerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Customer account not found"));

        PaymentMethod requestedMethod = request.paymentMethod() == null ? PaymentMethod.COD : request.paymentMethod();
        if (requestedMethod == PaymentMethod.CASH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cash payment is only available at counter");
        }

        return createOrder(
                customer,
                null,
                request.recipientName(),
                request.phone(),
                request.shippingAddress(),
                request.customerNote(),
                requestedMethod,
                OrderChannel.ONLINE,
                OrderStatus.PENDING,
                request.items(),
                requestedIds,
                request.couponCode(),
                request.expectedTotalAmount());
    }

    @Override
    @Transactional
    public OrderResponse createCounterSale(String employeeEmail, CreateCounterSaleRequest request) {
        Set<Long> requestedIds = uniqueVariantIds(request.items());
        AccountUser employee = accountUserRepository.findByEmailIgnoreCase(employeeEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Employee account not found"));
        if (!employee.isActive()
                || (employee.getRole() != UserRole.EMPLOYEE && employee.getRole() != UserRole.ADMIN)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only active staff can create counter sales");
        }

        AccountUser customer = null;
        if (request.customerId() != null) {
            customer = accountUserRepository.findById(request.customerId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found"));
            if (!customer.isActive() || customer.getRole() != UserRole.CUSTOMER) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected account is not an active customer");
            }
        }

        PaymentMethod paymentMethod = switch (request.paymentMethod()) {
            case CASH -> PaymentMethod.CASH;
            case BANK_TRANSFER -> PaymentMethod.BANK_TRANSFER;
        };
        return createOrder(
                customer,
                employee,
                request.recipientName(),
                request.phone(),
                "Bán tại quầy",
                null,
                paymentMethod,
                OrderChannel.COUNTER,
                OrderStatus.COMPLETED,
                request.items(),
                requestedIds,
                null,
                null);
    }

    private OrderResponse createOrder(
            AccountUser customer,
            AccountUser employee,
            String recipientName,
            String phone,
            String shippingAddress,
            String customerNote,
            PaymentMethod paymentMethod,
            OrderChannel channel,
            OrderStatus status,
            List<CreateOrderItemRequest> items,
            Set<Long> requestedIds,
            String couponCode,
            BigDecimal expectedTotalAmount) {
        List<ProductVariant> variants = productVariantRepository.findActiveForCheckout(requestedIds);
        if (variants.size() != requestedIds.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "One or more product variants are unavailable");
        }

        Map<Long, ProductVariant> variantsById = new HashMap<>();
        variants.forEach(variant -> variantsById.put(variant.getId(), variant));

        BigDecimal total = BigDecimal.ZERO;
        for (CreateOrderItemRequest item : items) {
            ProductVariant variant = variantsById.get(item.variantId());
            if (variant.getStock() < item.quantity()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Insufficient stock for variant " + variant.getSku());
            }
            total = total.add(variant.getPrice().multiply(BigDecimal.valueOf(item.quantity())));
        }

        Promotion promotion = null;
        BigDecimal discount = BigDecimal.ZERO;
        if (couponCode != null && !couponCode.isBlank()) {
            PromotionConsumption consumption = promotionService.consumeCoupon(
                    couponCode, items, variantsById, total);
            promotion = consumption.promotion();
            discount = consumption.quote().discountAmount();
            total = consumption.quote().totalAmount();
        }

        if (expectedTotalAmount != null && total.compareTo(expectedTotalAmount) != 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Order total changed; review the updated price before confirming");
        }

        StoreOrder order = new StoreOrder(
                customer,
                employee,
                recipientName.trim(),
                phone.trim(),
                shippingAddress.trim(),
                total,
                paymentMethod,
                channel,
                status,
                promotion,
                discount);
        order.setCustomerNote(customerNote == null || customerNote.isBlank() ? null : customerNote.trim());

        for (CreateOrderItemRequest item : items) {
            ProductVariant variant = variantsById.get(item.variantId());
            variant.decreaseStock(item.quantity());
            order.addItem(new StoreOrderItem(
                    variant,
                    variant.getProduct().getName(),
                    variant.getSku(),
                    variant.getColor(),
                    variant.getStorage(),
                    item.quantity(),
                    variant.getPrice()));
        }

        StoreOrder savedOrder = storeOrderRepository.save(order);
        if (notificationService != null && channel == OrderChannel.ONLINE) {
            if (customer != null) {
                notificationService.notifyUser(
                        customer,
                        "Đặt hàng thành công",
                        "Đơn " + savedOrder.getOrderNumber() + " đã được ghi nhận và đang chờ xác nhận.",
                        "payment",
                        "/orders");
            }
            notificationService.notifyAdmins(
                    "Đơn hàng mới cần xử lý",
                    "Đơn " + savedOrder.getOrderNumber() + " vừa được đặt.",
                    "payment",
                    "/admin",
                    customer != null ? customer.getId() : null);
        }
        return OrderResponseMapper.toResponse(savedOrder);
    }

    private Set<Long> uniqueVariantIds(List<CreateOrderItemRequest> items) {
        Set<Long> requestedIds = new HashSet<>();
        for (CreateOrderItemRequest item : items) {
            if (!requestedIds.add(item.variantId())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Each product variant may only appear once per order");
            }
        }
        return requestedIds;
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getCustomerOrders(String customerEmail) {
        var customer = accountUserRepository.findByEmailIgnoreCase(customerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Customer account not found"));
        return storeOrderRepository.findByCustomerIdOrderByCreatedAtDesc(customer.getId()).stream()
                .map(OrderResponseMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public OrderResponse cancelCustomerOrder(String customerEmail, Long orderId) {
        AccountUser customer = accountUserRepository.findByEmailIgnoreCase(customerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Customer account not found"));
        if (customer.getRole() != UserRole.CUSTOMER || !customer.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only active customers can cancel orders");
        }

        StoreOrder order = storeOrderRepository.findByIdAndCustomerIdForUpdate(orderId, customer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        orderCancellationService.cancel(order);
        if (notificationService != null) {
            notificationService.notifyUser(
                    customer,
                    "Đã hủy đơn hàng",
                    "Đơn " + order.getOrderNumber() + " đã được hủy thành công.",
                    "payment",
                    "/orders");
            notificationService.notifyAdmins(
                    "Khách hàng hủy đơn",
                    "Đơn " + order.getOrderNumber() + " vừa bị khách hàng hủy.",
                    "payment",
                    "/admin",
                    customer.getId());
        }
        return OrderResponseMapper.toResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse confirmDelivery(String customerEmail, Long orderId) {
        AccountUser customer = accountUserRepository.findByEmailIgnoreCase(customerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Customer account not found"));
        if (customer.getRole() != UserRole.CUSTOMER || !customer.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only active customers can confirm delivery");
        }

        StoreOrder order = storeOrderRepository.findByIdAndCustomerIdForUpdate(orderId, customer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.getChannel() != OrderChannel.ONLINE || !order.changeStatus(OrderStatus.DELIVERED)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Only shipped online orders can be confirmed as delivered");
        }
        if (notificationService != null) {
            notificationService.notifyUser(
                    customer,
                    "Đã xác nhận nhận hàng",
                    "Đơn " + order.getOrderNumber() + " đã giao thành công.",
                    "payment",
                    "/orders");
            notificationService.notifyAdmins(
                    "Khách đã nhận hàng",
                    "Khách hàng đã xác nhận nhận đơn " + order.getOrderNumber() + ".",
                    "payment",
                    "/admin",
                    customer.getId());
        }
        return OrderResponseMapper.toResponse(order);
    }
}
