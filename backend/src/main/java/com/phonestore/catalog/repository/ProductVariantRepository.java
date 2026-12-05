package com.phonestore.catalog.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.phonestore.catalog.model.ProductVariant;

import jakarta.persistence.LockModeType;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

    boolean existsBySku(String sku);

    boolean existsBySkuAndIdNot(String sku, Long id);

    @Query("""
            select variant
            from ProductVariant variant
            join fetch variant.product product
            join fetch product.brand
            join fetch product.category
            where variant.active = true
              and product.active = true
              and product.brand.active = true
              and product.category.active = true
            order by product.name, variant.color, variant.storage
            """)
    List<ProductVariant> findAllActiveForStaff();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select variant from ProductVariant variant where variant.id in :ids")
    List<ProductVariant> findAllForUpdate(@Param("ids") Collection<Long> ids);
}
