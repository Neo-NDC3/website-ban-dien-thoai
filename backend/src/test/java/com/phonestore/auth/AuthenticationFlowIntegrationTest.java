package com.phonestore.auth;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.phonestore.catalog.model.Brand;
import com.phonestore.catalog.model.Category;
import com.phonestore.catalog.model.Product;
import com.phonestore.catalog.model.ProductVariant;
import com.phonestore.catalog.repository.BrandRepository;
import com.phonestore.catalog.repository.CategoryRepository;
import com.phonestore.catalog.repository.ProductRepository;
import com.phonestore.order.repository.ProductVariantOrderRepository;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthenticationFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductVariantOrderRepository productVariantRepository;

    @Test
    void registrationLoginAndJwtAuthenticationWorkWithMySql() throws Exception {
        String email = "auth-test-" + UUID.randomUUID() + "@example.invalid";
        String password = "secure-test-password-123";
        String registrationBody = """
                {
                  "fullName": "PhoneStore Test Customer",
                  "email": "%s",
                  "password": "%s"
                }
                """.formatted(email, password);

        String registrationResponse = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationBody))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String token = JsonPath.read(registrationResponse, "$.accessToken");
        assertFalse(token.isBlank());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(email, password)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/customer/orders"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/customer/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void customerCanPlaceCodOrderAndReadItsHistory() throws Exception {
        String suffix = UUID.randomUUID().toString();
        Brand brand = brandRepository.saveAndFlush(new Brand("Test Brand " + suffix, "test-brand-" + suffix));
        Category category = categoryRepository.saveAndFlush(
                new Category("Test Category " + suffix, "test-category-" + suffix, null));
        Product product = productRepository.saveAndFlush(new Product(
                "Test Phone " + suffix, "test-phone-" + suffix, "Phone Test", null, null, brand, category));
        ProductVariant variant = productVariantRepository.saveAndFlush(new ProductVariant(
                "SKU-" + suffix,
                "Black",
                "128GB",
                new BigDecimal("1250000.00"),
                null,
                5,
                product));
        String email = "order-test-" + suffix + "@example.invalid";
        String password = "secure-test-password-123";
        String registrationResponse = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Order Test Customer",
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(email, password)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String token = JsonPath.read(registrationResponse, "$.accessToken");

        String orderResponse = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipientName": "Order Test Customer",
                                  "phone": "0900000000",
                                  "shippingAddress": "1 Test Street",
                                  "items": [{"variantId": %d, "quantity": 2}]
                                }
                                """.formatted(variant.getId())))
                .andExpect(status().isCreated())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.paymentMethod").value("COD"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number totalAmount = JsonPath.read(orderResponse, "$.totalAmount");
        assertEquals(2500000.0, totalAmount.doubleValue());
        mockMvc.perform(get("/api/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$[0].items[0].quantity").value(2));
        assertEquals(3, productVariantRepository.findById(variant.getId()).orElseThrow().getStock());
    }

    @Test
    void codOrderUsesLockedInventoryAndCurrentDatabasePrice() throws Exception {
        String suffix = UUID.randomUUID().toString();
        Brand brand = brandRepository.saveAndFlush(new Brand("Order Brand " + suffix, "order-brand-" + suffix));
        Category category = categoryRepository.saveAndFlush(
                new Category("Order Category " + suffix, "order-category-" + suffix, null));
        Product product = productRepository.saveAndFlush(new Product(
                "Order Phone " + suffix, "order-phone-" + suffix, "Phone Order", null, null, brand, category));
        ProductVariant variant = productVariantRepository.saveAndFlush(new ProductVariant(
                "ORDER-SKU-" + suffix,
                "Blue",
                "256GB",
                new BigDecimal("2000000.00"),
                null,
                3,
                product));
        String email = "cod-test-" + suffix + "@example.invalid";
        String password = "secure-test-password-123";
        String registrationResponse = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "COD Test Customer",
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(email, password)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String token = JsonPath.read(registrationResponse, "$.accessToken");

        String orderResponse = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipientName": "COD Test Customer",
                                  "phone": "0900000000",
                                  "shippingAddress": "2 Test Street",
                                  "items": [{"variantId": %d, "quantity": 2}]
                                }
                                """.formatted(variant.getId())))
                .andExpect(status().isCreated())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.paymentMethod").value("COD"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$.status").value("PENDING"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number totalAmount = JsonPath.read(orderResponse, "$.totalAmount");
        assertEquals(4000000.0, totalAmount.doubleValue());
        assertEquals(1, productVariantRepository.findById(variant.getId()).orElseThrow().getStock());
        mockMvc.perform(get("/api/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                        "$[0].items[0].unitPrice").value(2000000.0));
    }
}
