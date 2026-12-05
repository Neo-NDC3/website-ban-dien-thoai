package com.phonestore.promotion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;
import com.phonestore.catalog.model.Brand;
import com.phonestore.catalog.model.Category;
import com.phonestore.catalog.model.Product;
import com.phonestore.catalog.model.ProductVariant;
import com.phonestore.catalog.repository.BrandRepository;
import com.phonestore.catalog.repository.CategoryRepository;
import com.phonestore.catalog.repository.ProductRepository;
import com.phonestore.catalog.repository.ProductVariantRepository;
import com.phonestore.promotion.repository.PromotionRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PromotionFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountUserRepository accountUserRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductVariantRepository variantRepository;

    @Autowired
    private PromotionRepository promotionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void customerUsesPromotionAndCancellationReleasesUsage() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String password = "secure-integration-password";
        String adminEmail = "promotion-admin-" + suffix + "@example.invalid";
        String customerEmail = "promotion-customer-" + suffix + "@example.invalid";
        accountUserRepository.saveAndFlush(new AccountUser(
                "Promotion Admin", adminEmail, passwordEncoder.encode(password), UserRole.ADMIN));
        accountUserRepository.saveAndFlush(new AccountUser(
                "Promotion Customer", customerEmail, passwordEncoder.encode(password), UserRole.CUSTOMER));
        String adminToken = login(adminEmail, password);
        String customerToken = login(customerEmail, password);

        Brand brand = brandRepository.saveAndFlush(new Brand("Promotion Brand " + suffix, "promotion-brand-" + suffix));
        Category category = categoryRepository.saveAndFlush(
                new Category("Promotion Category " + suffix, "promotion-category-" + suffix, null));
        Product product = productRepository.saveAndFlush(new Product(
                "Promotion Phone " + suffix, "promotion-phone-" + suffix, null, null, null, brand, category));
        ProductVariant variant = variantRepository.saveAndFlush(new ProductVariant(
                "PROMOTION-SKU-" + suffix,
                "Black",
                "128GB",
                new BigDecimal("1000.00"),
                null,
                5,
                product));
        String code = ("SAVE" + UUID.randomUUID().toString().replace("-", ""))
                .substring(0, 20)
                .toUpperCase(Locale.ROOT);
        String promotionJson = """
                {
                  "name":"Integration promotion",
                  "code":"%s",
                  "discountType":"PERCENTAGE",
                  "discountValue":10,
                  "minimumOrderAmount":500,
                  "startDate":"%s",
                  "endDate":"%s",
                  "maxUses":2
                }
                """.formatted(code, LocalDate.now().minusDays(1), LocalDate.now().plusDays(1));
        String promotionResponse = mockMvc.perform(post("/api/admin/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionJson))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Number promotionId = JsonPath.read(promotionResponse, "$.id");

        String itemsJson = """
                [{"variantId":%d,"quantity":2}]
                """.formatted(variant.getId());
        mockMvc.perform(post("/api/promotions/validate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s","items":%s}
                                """.formatted(code.toLowerCase(), itemsJson)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderSubtotal").value(2000.0))
                .andExpect(jsonPath("$.discountAmount").value(200.0))
                .andExpect(jsonPath("$.totalAmount").value(1800.0));

        String orderResponse = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipientName":"Promotion Customer",
                                  "phone":"0900000000",
                                  "shippingAddress":"1 Test Street",
                                  "couponCode":"%s",
                                  "items":%s
                                }
                                """.formatted(code, itemsJson)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.couponCode").value(code))
                .andExpect(jsonPath("$.discountAmount").value(200.0))
                .andExpect(jsonPath("$.totalAmount").value(1800.0))
                .andReturn()
                .getResponse()
                .getContentAsString();
        Number orderId = JsonPath.read(orderResponse, "$.id");
        assertEquals(3, variantRepository.findById(variant.getId()).orElseThrow().getStock());
        assertEquals(1, promotionRepository.findById(promotionId.longValue()).orElseThrow().getUsedCount());

        mockMvc.perform(patch("/api/admin/orders/{orderId}/status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"CANCELLED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertEquals(5, variantRepository.findById(variant.getId()).orElseThrow().getStock());
        assertEquals(0, promotionRepository.findById(promotionId.longValue()).orElseThrow().getUsedCount());

        mockMvc.perform(delete("/api/admin/promotions/{promotionId}", promotionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isConflict());

        String unusedCode = code + "X";
        String unusedPromotionJson = """
                {
                  "name":"Unused integration promotion",
                  "code":"%s",
                  "discountType":"PERCENTAGE",
                  "discountValue":10,
                  "minimumOrderAmount":0,
                  "startDate":"%s",
                  "endDate":"%s"
                }
                """.formatted(unusedCode, LocalDate.now().minusDays(1), LocalDate.now().plusDays(1));
        String unusedPromotionResponse = mockMvc.perform(post("/api/admin/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unusedPromotionJson))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Number unusedPromotionId = JsonPath.read(unusedPromotionResponse, "$.id");

        mockMvc.perform(delete("/api/admin/promotions/{promotionId}", unusedPromotionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        assertFalse(promotionRepository.existsById(unusedPromotionId.longValue()));
    }

    private String login(String email, String password) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(response, "$.accessToken");
    }
}
