package com.phonestore.catalog.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;
import com.phonestore.catalog.dto.CreateProductReviewRequest;
import com.phonestore.catalog.dto.ProductReviewResponse;
import com.phonestore.catalog.dto.ProductReviewSummaryResponse;
import com.phonestore.catalog.model.Product;
import com.phonestore.catalog.model.ProductReview;
import com.phonestore.catalog.repository.ProductRepository;
import com.phonestore.catalog.repository.ProductReviewRepository;

@Service
@Transactional(readOnly = true)
public class DefaultProductReviewService implements ProductReviewService {

    private final ProductRepository productRepository;
    private final ProductReviewRepository productReviewRepository;
    private final AccountUserRepository accountUserRepository;

    public DefaultProductReviewService(
            ProductRepository productRepository,
            ProductReviewRepository productReviewRepository,
            AccountUserRepository accountUserRepository) {
        this.productRepository = productRepository;
        this.productReviewRepository = productReviewRepository;
        this.accountUserRepository = accountUserRepository;
    }

    @Override
    public ProductReviewSummaryResponse getReviews(Long productId) {
        requireActiveProduct(productId);
        List<ProductReview> reviews = productReviewRepository.findByProductIdOrderByCreatedAtDesc(productId);

        Map<Integer, Long> ratingCounts = new LinkedHashMap<>();
        for (int star = 5; star >= 1; star--) {
            ratingCounts.put(star, 0L);
        }

        long sum = 0L;
        for (ProductReview review : reviews) {
            int star = review.getRating();
            sum += star;
            ratingCounts.computeIfPresent(star, (key, count) -> count + 1L);
        }

        long totalReviews = reviews.size();
        double averageRating = totalReviews == 0
                ? 0.0
                : Math.round(((double) sum / totalReviews) * 10.0) / 10.0;

        List<ProductReviewResponse> reviewResponses = reviews.stream()
                .map(this::toResponse)
                .toList();

        return new ProductReviewSummaryResponse(averageRating, totalReviews, ratingCounts, reviewResponses);
    }

    @Override
    @Transactional
    public ProductReviewResponse createReview(
            Long productId,
            String userEmail,
            CreateProductReviewRequest request) {
        Product product = requireActiveProduct(productId);
        AccountUser user = accountUserRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));

        String comment = request.comment() == null ? "" : request.comment().trim();
        if (comment.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng nhập nội dung bình luận");
        }

        ProductReview saved = productReviewRepository.save(
                new ProductReview(product, user, request.rating(), comment));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void deleteReview(Long productId, Long reviewId, String userEmail) {
        ProductReview review = productReviewRepository.findById(reviewId)
                .filter(item -> item.getProduct().getId().equals(productId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));

        AccountUser currentUser = accountUserRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));

        boolean isOwner = review.getUser().getId().equals(currentUser.getId());
        boolean isAdmin = currentUser.getRole() == UserRole.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to delete this review");
        }

        productReviewRepository.delete(review);
    }

    private Product requireActiveProduct(Long productId) {
        return productRepository.findByIdAndActiveTrue(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private ProductReviewResponse toResponse(ProductReview review) {
        AccountUser author = review.getUser();
        return new ProductReviewResponse(
                review.getId(),
                review.getProduct().getId(),
                author.getId(),
                author.getFullName(),
                review.getRating(),
                review.getComment(),
                review.getCreatedAt());
    }
}
