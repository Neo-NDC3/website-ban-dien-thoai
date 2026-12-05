package com.phonestore.order.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;

import com.phonestore.auth.model.AccountUser;
import com.phonestore.promotion.model.Promotion;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
public class StoreOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 36)
    private String orderNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private AccountUser customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_employee_id")
    private AccountUser createdByEmployee;

    @Column(nullable = false, length = 120)
    private String recipientName;

    @Column(nullable = false, length = 30)
    private String phone;

    @Column(nullable = false, length = 500)
    private String shippingAddress;

    @Column(length = 500)
    private String customerNote;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod paymentMethod = PaymentMethod.COD;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderChannel channel = OrderChannel.ONLINE;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "promotion_id")
    private Promotion promotion;

    @Column(length = 40)
    private String couponCode;

    @Column(nullable = false, precision = 14, scale = 2, columnDefinition = "DECIMAL(14,2) DEFAULT 0.00")
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<StoreOrderItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("changedAt ASC")
    private List<OrderStatusHistory> statusHistory = new ArrayList<>();

    protected StoreOrder() {
    }

    public StoreOrder(
            AccountUser customer,
            String recipientName,
            String phone,
            String shippingAddress,
            BigDecimal totalAmount) {
        this(customer, null, recipientName, phone, shippingAddress, totalAmount, PaymentMethod.COD,
                OrderChannel.ONLINE, OrderStatus.PENDING);
    }

    public StoreOrder(
            AccountUser customer,
            AccountUser createdByEmployee,
            String recipientName,
            String phone,
            String shippingAddress,
            BigDecimal totalAmount,
            PaymentMethod paymentMethod,
            OrderChannel channel,
            OrderStatus status) {
        this(customer, createdByEmployee, recipientName, phone, shippingAddress, totalAmount,
                paymentMethod, channel, status, null, BigDecimal.ZERO);
    }

    public StoreOrder(
            AccountUser customer,
            AccountUser createdByEmployee,
            String recipientName,
            String phone,
            String shippingAddress,
            BigDecimal totalAmount,
            PaymentMethod paymentMethod,
            OrderChannel channel,
            OrderStatus status,
            Promotion promotion,
            BigDecimal discountAmount) {
        this.orderNumber = UUID.randomUUID().toString();
        this.customer = customer;
        this.createdByEmployee = createdByEmployee;
        this.recipientName = recipientName;
        this.phone = phone;
        this.shippingAddress = shippingAddress;
        this.totalAmount = totalAmount;
        this.paymentMethod = paymentMethod;
        this.channel = channel;
        this.status = status;
        this.promotion = promotion;
        this.couponCode = promotion == null ? null : promotion.getCode();
        this.discountAmount = discountAmount;
        recordStatusHistory(status);
    }

    public void addItem(StoreOrderItem item) {
        items.add(item);
        item.setOrder(this);
    }

    public boolean changeStatus(OrderStatus nextStatus) {
        boolean allowed = switch (status) {
            case PENDING -> nextStatus == OrderStatus.CONFIRMED || nextStatus == OrderStatus.CANCELLED;
            case CONFIRMED -> nextStatus == OrderStatus.SHIPPED || nextStatus == OrderStatus.CANCELLED;
            case SHIPPED -> nextStatus == OrderStatus.DELIVERED;
            case DELIVERED, COMPLETED, CANCELLED -> false;
        };
        if (!allowed) {
            return false;
        }
        status = nextStatus;
        recordStatusHistory(nextStatus);
        return true;
    }

    private void recordStatusHistory(OrderStatus nextStatus) {
        statusHistory.add(new OrderStatusHistory(this, nextStatus));
    }

    public Long getId() {
        return id;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public AccountUser getCustomer() {
        return customer;
    }

    public AccountUser getCreatedByEmployee() {
        return createdByEmployee;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public String getPhone() {
        return phone;
    }

    public String getShippingAddress() {
        return shippingAddress;
    }

    public String getCustomerNote() {
        return customerNote;
    }

    public void setCustomerNote(String customerNote) {
        this.customerNote = customerNote;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public OrderChannel getChannel() {
        return channel;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Promotion getPromotion() {
        return promotion;
    }

    public String getCouponCode() {
        return couponCode;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount == null ? BigDecimal.ZERO : discountAmount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<StoreOrderItem> getItems() {
        return items;
    }

    public List<OrderStatusHistory> getStatusHistory() {
        return statusHistory;
    }
}
