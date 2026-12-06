package com.phonestore.catalog.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;
import com.phonestore.catalog.dto.CreateProductReviewRequest;
import com.phonestore.catalog.dto.ProductReviewReplyRequest;
import com.phonestore.catalog.dto.ProductReviewSummaryResponse;
import com.phonestore.catalog.dto.UpdateProductReviewRequest;
import com.phonestore.catalog.model.Brand;
import com.phonestore.catalog.model.Category;
import com.phonestore.catalog.model.Product;
import com.phonestore.catalog.model.ProductReview;
import com.phonestore.catalog.model.ProductReviewReply;
import com.phonestore.catalog.repository.ProductRepository;
import com.phonestore.catalog.repository.ProductReviewReplyRepository;
import com.phonestore.catalog.repository.ProductReviewRepository;

class DefaultProductReviewServiceTest {

    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final ProductReviewRepository productReviewRepository = mock(ProductReviewRepository.class);
    private final ProductReviewReplyRepository productReviewReplyRepository = mock(ProductReviewReplyRepository.class);
    private final AccountUserRepository accountUserRepository = mock(AccountUserRepository.class);
    private final DefaultProductReviewService service = new DefaultProductReviewService(
            productRepository, productReviewRepository, productReviewReplyRepository, accountUserRepository);

    @Test
    void summarizesAverageRatingAndCountsAcrossStars() {
        Product product = createProduct(10L);
        AccountUser userA = createUser(1L, "Nguyen Van A", "a@example.com", UserRole.CUSTOMER);
        AccountUser userB = createUser(2L, "Tran Thi B", "b@example.com", UserRole.CUSTOMER);

        ProductReview review5 = new ProductReview(product, userA, 5, "Rất mượt");
        ReflectionTestUtils.setField(review5, "id", 101L);
        ProductReview review4 = new ProductReview(product, userB, 4, "Pin ổn");
        ReflectionTestUtils.setField(review4, "id", 102L);

        when(productRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(product));
        when(productReviewRepository.findByProductIdOrderByCreatedAtDesc(10L))
                .thenReturn(List.of(review5, review4));
        when(productReviewReplyRepository.findByReviewIdInOrderByCreatedAtAsc(List.of(101L, 102L)))
                .thenReturn(List.of());

        ProductReviewSummaryResponse summary = service.getReviews(10L);

        assertEquals(4.5, summary.averageRating());
        assertEquals(2L, summary.totalReviews());
        assertEquals(1L, summary.ratingCounts().get(5));
        assertEquals(1L, summary.ratingCounts().get(4));
        assertEquals(0L, summary.ratingCounts().get(1));
        assertEquals(2, summary.reviews().size());
    }

    @Test
    void createsTrimmedReviewForAuthenticatedUser() {
        Product product = createProduct(10L);
        AccountUser user = createUser(1L, "Nguyen Van A", "a@example.com", UserRole.CUSTOMER);

        when(productRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(product));
        when(accountUserRepository.findByEmailIgnoreCase("a@example.com")).thenReturn(Optional.of(user));
        when(productReviewRepository.save(any(ProductReview.class))).thenAnswer(invocation -> {
            ProductReview saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 200L);
            return saved;
        });

        var response = service.createReview(10L, "a@example.com", new CreateProductReviewRequest(5, "  Máy đẹp  "));

        assertEquals(200L, response.id());
        assertEquals("Nguyen Van A", response.authorName());
        assertEquals(5, response.rating());
        assertEquals("Máy đẹp", response.comment());
    }

    @Test
    void updatesOwnReviewAndSetsUpdatedAt() {
        Product product = createProduct(10L);
        AccountUser owner = createUser(1L, "Owner", "owner@example.com", UserRole.CUSTOMER);
        ProductReview review = new ProductReview(product, owner, 4, "Ổn");
        ReflectionTestUtils.setField(review, "id", 250L);

        when(productReviewRepository.findById(250L)).thenReturn(Optional.of(review));
        when(accountUserRepository.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(owner));
        when(productReviewRepository.save(any(ProductReview.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(productReviewReplyRepository.findByReviewIdInOrderByCreatedAtAsc(List.of(250L))).thenReturn(List.of());

        var response = service.updateReview(10L, 250L, "owner@example.com", new UpdateProductReviewRequest(5, "Rất tốt"));

        assertEquals(5, response.rating());
        assertEquals("Rất tốt", response.comment());
        assertNotNull(response.updatedAt());
    }

    @Test
    void createsReplyToReview() {
        Product product = createProduct(10L);
        AccountUser owner = createUser(1L, "Owner", "owner@example.com", UserRole.CUSTOMER);
        AccountUser admin = createUser(9L, "Admin", "admin@example.com", UserRole.ADMIN);
        ProductReview review = new ProductReview(product, owner, 5, "Tốt");
        ReflectionTestUtils.setField(review, "id", 260L);

        when(productReviewRepository.findById(260L)).thenReturn(Optional.of(review));
        when(accountUserRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(admin));
        when(productReviewReplyRepository.save(any(ProductReviewReply.class))).thenAnswer(invocation -> {
            ProductReviewReply saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 500L);
            return saved;
        });

        var reply = service.createReply(10L, 260L, "admin@example.com", new ProductReviewReplyRequest("  Cảm ơn bạn! "));

        assertEquals(500L, reply.id());
        assertEquals("Admin", reply.authorName());
        assertEquals("ADMIN", reply.authorRole());
        assertEquals("Cảm ơn bạn!", reply.comment());
    }

    @Test
    void forbidsDeletingReviewByAnotherCustomer() {
        Product product = createProduct(10L);
        AccountUser owner = createUser(1L, "Owner", "owner@example.com", UserRole.CUSTOMER);
        AccountUser other = createUser(2L, "Other", "other@example.com", UserRole.CUSTOMER);
        ProductReview review = new ProductReview(product, owner, 5, "Tốt");
        ReflectionTestUtils.setField(review, "id", 300L);

        when(productReviewRepository.findById(300L)).thenReturn(Optional.of(review));
        when(accountUserRepository.findByEmailIgnoreCase("other@example.com")).thenReturn(Optional.of(other));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.deleteReview(10L, 300L, "other@example.com"));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void allowsAdminToDeleteAnyReview() {
        Product product = createProduct(10L);
        AccountUser owner = createUser(1L, "Owner", "owner@example.com", UserRole.CUSTOMER);
        AccountUser admin = createUser(9L, "Admin", "admin@example.com", UserRole.ADMIN);
        ProductReview review = new ProductReview(product, owner, 3, "Tạm");
        ReflectionTestUtils.setField(review, "id", 301L);

        when(productReviewRepository.findById(301L)).thenReturn(Optional.of(review));
        when(accountUserRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(admin));

        service.deleteReview(10L, 301L, "admin@example.com");

        verify(productReviewRepository).delete(review);
    }

    private Product createProduct(Long id) {
        Brand brand = new Brand("Apple", "apple");
        Category category = new Category("Flagship", "flagship", "Điện thoại cao cấp");
        Product product = new Product("iPhone 15", "iphone-15", "A3090", "Mo ta", null, brand, category);
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }

    private AccountUser createUser(Long id, String fullName, String email, UserRole role) {
        AccountUser user = new AccountUser(fullName, email, "hash", role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
