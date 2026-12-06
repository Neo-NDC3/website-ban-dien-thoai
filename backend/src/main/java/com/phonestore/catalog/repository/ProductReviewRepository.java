package com.phonestore.catalog.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.phonestore.catalog.model.ProductReview;

public interface ProductReviewRepository extends JpaRepository<ProductReview, Long> {

    @EntityGraph(attributePaths = "user")
    List<ProductReview> findByProductIdOrderByCreatedAtDesc(Long productId);

    @Query("""
            select review.product.id, avg(review.rating), count(review)
            from ProductReview review
            where review.product.id in :productIds
            group by review.product.id
            """)
    List<Object[]> summarizeByProductIds(@Param("productIds") List<Long> productIds);
}
