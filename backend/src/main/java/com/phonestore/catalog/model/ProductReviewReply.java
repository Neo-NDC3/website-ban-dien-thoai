package com.phonestore.catalog.model;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import com.phonestore.auth.model.AccountUser;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "product_review_replies", indexes = {
        @Index(name = "idx_review_replies_review_created", columnList = "review_id,created_at")
})
public class ProductReviewReply {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_id", nullable = false)
    private ProductReview review;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AccountUser user;

    @Column(nullable = false, length = 1000)
    private String comment;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;

    protected ProductReviewReply() {
    }

    public ProductReviewReply(ProductReview review, AccountUser user, String comment) {
        this.review = review;
        this.user = user;
        this.comment = comment;
    }

    public void update(String comment) {
        this.comment = comment;
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public ProductReview getReview() {
        return review;
    }

    public AccountUser getUser() {
        return user;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
