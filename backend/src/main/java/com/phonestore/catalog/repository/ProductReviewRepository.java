package com.phonestore.catalog.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.phonestore.catalog.model.ProductReview;

public interface ProductReviewRepository extends JpaRepository<ProductReview, Long> {

    @EntityGraph(attributePaths = "user")
    List<ProductReview> findByProductIdOrderByCreatedAtDesc(Long productId);
}
