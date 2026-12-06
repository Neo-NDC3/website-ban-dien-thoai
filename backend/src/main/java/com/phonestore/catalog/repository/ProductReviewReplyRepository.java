package com.phonestore.catalog.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.phonestore.catalog.model.ProductReviewReply;

public interface ProductReviewReplyRepository extends JpaRepository<ProductReviewReply, Long> {

    @EntityGraph(attributePaths = "user")
    List<ProductReviewReply> findByReviewIdInOrderByCreatedAtAsc(List<Long> reviewIds);
}
