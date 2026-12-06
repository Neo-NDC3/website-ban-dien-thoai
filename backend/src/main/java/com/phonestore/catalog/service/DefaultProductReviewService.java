package com.phonestore.catalog.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;
import com.phonestore.catalog.dto.CreateProductReviewRequest;
import com.phonestore.catalog.dto.ProductReviewReplyRequest;
import com.phonestore.catalog.dto.ProductReviewReplyResponse;
import com.phonestore.catalog.dto.ProductReviewResponse;
import com.phonestore.catalog.dto.ProductReviewSummaryResponse;
import com.phonestore.catalog.dto.UpdateProductReviewRequest;
import com.phonestore.catalog.model.Product;
import com.phonestore.catalog.model.ProductReview;
import com.phonestore.catalog.model.ProductReviewReply;
import com.phonestore.catalog.repository.ProductRepository;
import com.phonestore.catalog.repository.ProductReviewReplyRepository;
import com.phonestore.catalog.repository.ProductReviewRepository;
import com.phonestore.notification.service.NotificationService;

@Service
@Transactional(readOnly = true)
public class DefaultProductReviewService implements ProductReviewService {

    private final ProductRepository productRepository;
    private final ProductReviewRepository productReviewRepository;
    private final ProductReviewReplyRepository productReviewReplyRepository;
    private final AccountUserRepository accountUserRepository;
    private final NotificationService notificationService;

    public DefaultProductReviewService(
            ProductRepository productRepository,
            ProductReviewRepository productReviewRepository,
            ProductReviewReplyRepository productReviewReplyRepository,
            AccountUserRepository accountUserRepository) {
        this(
                productRepository,
                productReviewRepository,
                productReviewReplyRepository,
                accountUserRepository,
                null);
    }

    @Autowired
    public DefaultProductReviewService(
            ProductRepository productRepository,
            ProductReviewRepository productReviewRepository,
            ProductReviewReplyRepository productReviewReplyRepository,
            AccountUserRepository accountUserRepository,
            NotificationService notificationService) {
        this.productRepository = productRepository;
        this.productReviewRepository = productReviewRepository;
        this.productReviewReplyRepository = productReviewReplyRepository;
        this.accountUserRepository = accountUserRepository;
        this.notificationService = notificationService;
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

        Map<Long, List<ProductReviewReplyResponse>> repliesByReviewId = loadReplies(reviews);

        List<ProductReviewResponse> reviewResponses = reviews.stream()
                .map(review -> toResponse(review, repliesByReviewId.getOrDefault(review.getId(), List.of())))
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
        AccountUser user = requireUser(userEmail);
        String comment = normalizeText(request.comment(), "Vui lòng nhập nội dung bình luận");

        ProductReview saved = productReviewRepository.save(
                new ProductReview(product, user, request.rating(), comment));
        if (notificationService != null) {
            notificationService.notifyAdmins(
                    "Đánh giá sản phẩm mới",
                    user.getFullName() + " vừa đánh giá " + request.rating() + "★ cho " + product.getName() + ".",
                    "message",
                    "/products/" + product.getId(),
                    user.getId());
        }
        return toResponse(saved, List.of());
    }

    @Override
    @Transactional
    public ProductReviewResponse updateReview(
            Long productId,
            Long reviewId,
            String userEmail,
            UpdateProductReviewRequest request) {
        ProductReview review = requireReview(productId, reviewId);
        AccountUser currentUser = requireUser(userEmail);

        if (!review.getUser().getId().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to edit this review");
        }

        String comment = normalizeText(request.comment(), "Vui lòng nhập nội dung bình luận");
        review.update(request.rating(), comment);
        ProductReview saved = productReviewRepository.save(review);
        List<ProductReviewReplyResponse> replies = loadReplies(List.of(saved))
                .getOrDefault(saved.getId(), List.of());
        return toResponse(saved, replies);
    }

    @Override
    @Transactional
    public void deleteReview(Long productId, Long reviewId, String userEmail) {
        ProductReview review = requireReview(productId, reviewId);
        AccountUser currentUser = requireUser(userEmail);

        boolean isOwner = review.getUser().getId().equals(currentUser.getId());
        boolean isAdmin = currentUser.getRole() == UserRole.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to delete this review");
        }

        productReviewRepository.delete(review);
    }

    @Override
    @Transactional
    public ProductReviewReplyResponse createReply(
            Long productId,
            Long reviewId,
            String userEmail,
            ProductReviewReplyRequest request) {
        ProductReview review = requireReview(productId, reviewId);
        AccountUser user = requireUser(userEmail);
        String comment = normalizeText(request.comment(), "Vui lòng nhập nội dung phản hồi");

        ProductReviewReply saved = productReviewReplyRepository.save(
                new ProductReviewReply(review, user, comment));
        if (notificationService != null && !review.getUser().getId().equals(user.getId())) {
            notificationService.notifyUser(
                    review.getUser(),
                    "Có phản hồi bình luận mới",
                    user.getFullName() + " đã trả lời bình luận của bạn.",
                    "message",
                    "/products/" + productId);
        }
        return toReplyResponse(saved);
    }

    @Override
    @Transactional
    public ProductReviewReplyResponse updateReply(
            Long productId,
            Long reviewId,
            Long replyId,
            String userEmail,
            ProductReviewReplyRequest request) {
        ProductReviewReply reply = requireReply(productId, reviewId, replyId);
        AccountUser currentUser = requireUser(userEmail);

        if (!reply.getUser().getId().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to edit this reply");
        }

        String comment = normalizeText(request.comment(), "Vui lòng nhập nội dung phản hồi");
        reply.update(comment);
        return toReplyResponse(productReviewReplyRepository.save(reply));
    }

    @Override
    @Transactional
    public void deleteReply(Long productId, Long reviewId, Long replyId, String userEmail) {
        ProductReviewReply reply = requireReply(productId, reviewId, replyId);
        AccountUser currentUser = requireUser(userEmail);

        boolean isOwner = reply.getUser().getId().equals(currentUser.getId());
        boolean isAdmin = currentUser.getRole() == UserRole.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to delete this reply");
        }

        productReviewReplyRepository.delete(reply);
    }

    private Product requireActiveProduct(Long productId) {
        return productRepository.findByIdAndActiveTrue(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private AccountUser requireUser(String userEmail) {
        return accountUserRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private ProductReview requireReview(Long productId, Long reviewId) {
        return productReviewRepository.findById(reviewId)
                .filter(item -> item.getProduct().getId().equals(productId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
    }

    private ProductReviewReply requireReply(Long productId, Long reviewId, Long replyId) {
        return productReviewReplyRepository.findById(replyId)
                .filter(item -> item.getReview().getId().equals(reviewId))
                .filter(item -> item.getReview().getProduct().getId().equals(productId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reply not found"));
    }

    private String normalizeText(String raw, String emptyMessage) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, emptyMessage);
        }
        return trimmed;
    }

    private Map<Long, List<ProductReviewReplyResponse>> loadReplies(List<ProductReview> reviews) {
        List<Long> reviewIds = reviews.stream()
                .map(ProductReview::getId)
                .filter(id -> id != null)
                .toList();
        if (reviewIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<ProductReviewReplyResponse>> grouped = new HashMap<>();
        for (ProductReviewReply reply : productReviewReplyRepository.findByReviewIdInOrderByCreatedAtAsc(reviewIds)) {
            grouped.computeIfAbsent(reply.getReview().getId(), key -> new ArrayList<>())
                    .add(toReplyResponse(reply));
        }
        return grouped;
    }

    private ProductReviewResponse toResponse(ProductReview review, List<ProductReviewReplyResponse> replies) {
        AccountUser author = review.getUser();
        return new ProductReviewResponse(
                review.getId(),
                review.getProduct().getId(),
                author.getId(),
                author.getFullName(),
                review.getRating(),
                review.getComment(),
                review.getCreatedAt(),
                review.getUpdatedAt(),
                replies);
    }

    private ProductReviewReplyResponse toReplyResponse(ProductReviewReply reply) {
        AccountUser author = reply.getUser();
        return new ProductReviewReplyResponse(
                reply.getId(),
                reply.getReview().getId(),
                author.getId(),
                author.getFullName(),
                author.getRole().name(),
                reply.getComment(),
                reply.getCreatedAt(),
                reply.getUpdatedAt());
    }
}
