package com.phonestore.order.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.phonestore.order.model.StoreOrder;

import jakarta.persistence.LockModeType;

public interface StoreOrderRepository extends JpaRepository<StoreOrder, Long> {

    List<StoreOrder> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    boolean existsByPromotion_Id(Long promotionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select storeOrder from StoreOrder storeOrder where storeOrder.id = :orderId")
    Optional<StoreOrder> findByIdForUpdate(@Param("orderId") Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select storeOrder
            from StoreOrder storeOrder
            where storeOrder.id = :orderId
              and storeOrder.customer.id = :customerId
            """)
    Optional<StoreOrder> findByIdAndCustomerIdForUpdate(
            @Param("orderId") Long orderId,
            @Param("customerId") Long customerId);

    @EntityGraph(attributePaths = {"customer", "items", "items.variant", "items.variant.product"})
    List<StoreOrder> findAllByOrderByCreatedAtDesc();

    @Query(value = """
            select month(coalesce(history.changed_at, order_record.created_at)) as monthNumber,
                   sum(order_record.total_amount) as revenue,
                   count(*) as orderCount
            from orders order_record
            left join order_status_history history
              on history.order_id = order_record.id
             and ((order_record.channel = 'ONLINE' and history.status = 'DELIVERED')
               or (order_record.channel = 'COUNTER' and history.status = 'COMPLETED'))
            where ((order_record.channel = 'ONLINE' and order_record.status = 'DELIVERED')
                or (order_record.channel = 'COUNTER' and order_record.status = 'COMPLETED'))
              and year(coalesce(history.changed_at, order_record.created_at)) = :year
            group by month(coalesce(history.changed_at, order_record.created_at))
            order by month(coalesce(history.changed_at, order_record.created_at))
            """, nativeQuery = true)
    List<MonthlyRevenueProjection> findMonthlyRevenue(@Param("year") int year);

    interface MonthlyRevenueProjection {
        Integer getMonthNumber();

        java.math.BigDecimal getRevenue();

        Long getOrderCount();
    }
}
