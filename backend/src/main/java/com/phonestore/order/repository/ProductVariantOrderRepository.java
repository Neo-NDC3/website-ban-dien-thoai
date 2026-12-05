package com.phonestore.order.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.phonestore.catalog.model.ProductVariant;

import jakarta.persistence.LockModeType;

public interface ProductVariantOrderRepository extends JpaRepository<ProductVariant, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select variant
            from ProductVariant variant
            join fetch variant.product product
            join fetch product.brand
            join fetch product.category
            where variant.id in :ids
              and variant.active = true
              and product.active = true
              and product.brand.active = true
              and product.category.active = true
            """)
    List<ProductVariant> findActiveForCheckout(@Param("ids") Collection<Long> ids);
}
