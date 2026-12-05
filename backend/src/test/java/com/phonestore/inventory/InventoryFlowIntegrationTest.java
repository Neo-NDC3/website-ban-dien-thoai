package com.phonestore.inventory;

import java.math.BigDecimal;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class InventoryFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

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

    @Test
    void employeeCanReceiveAndCancelPurchaseReceiptsWithoutPrematureStockChanges() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String adminEmail = "inventory-admin-" + suffix + "@example.invalid";
        String adminPassword = "secure-admin-password-123";
        accountUserRepository.saveAndFlush(new AccountUser(
                "Inventory Admin", adminEmail, passwordEncoder.encode(adminPassword), UserRole.ADMIN));
        String adminToken = login(adminEmail, adminPassword);
        String employeeEmail = "inventory-employee-" + suffix + "@example.invalid";
        String employeePassword = "secure-employee-password-123";
        mockMvc.perform(post("/api/admin/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName":"Inventory Employee",
                                  "email":"%s",
                                  "password":"%s"
                                }
                                """.formatted(employeeEmail, employeePassword)))
                .andExpect(status().isCreated());
        String employeeToken = login(employeeEmail, employeePassword);

        Brand brand = brandRepository.saveAndFlush(new Brand("Inventory Brand " + suffix, "inventory-brand-" + suffix));
        Category category = categoryRepository.saveAndFlush(
                new Category("Inventory Category " + suffix, "inventory-category-" + suffix, null));
        Product product = productRepository.saveAndFlush(new Product(
                "Inventory Phone " + suffix, "inventory-phone-" + suffix, null, null, null, brand, category));
        ProductVariant variant = variantRepository.saveAndFlush(new ProductVariant(
                "INVENTORY-SKU-" + suffix,
                "Black",
                "128GB",
                new BigDecimal("1000000.00"),
                null,
                4,
                product));

        mockMvc.perform(get("/api/staff/purchase-receipts"))
                .andExpect(status().isUnauthorized());

        String draftResponse = mockMvc.perform(post("/api/staff/purchase-receipts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "items":[{"variantId":%d,"quantity":5,"unitCost":800000.00}]
                                }
                                """.formatted(variant.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.supplierId").doesNotExist())
                .andExpect(jsonPath("$.supplierName").doesNotExist())
                .andExpect(jsonPath("$.totalAmount").value(4000000.0))
                .andReturn()
                .getResponse()
                .getContentAsString();
        Number receiptId = JsonPath.read(draftResponse, "$.id");
        assertEquals(4, variantRepository.findById(variant.getId()).orElseThrow().getStock());

        mockMvc.perform(patch("/api/staff/purchase-receipts/{id}/receive", receiptId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECEIVED"));
        assertEquals(9, variantRepository.findById(variant.getId()).orElseThrow().getStock());
        mockMvc.perform(patch("/api/staff/purchase-receipts/{id}/receive", receiptId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken))
                .andExpect(status().isConflict());
        assertEquals(9, variantRepository.findById(variant.getId()).orElseThrow().getStock());

        String cancelledDraft = mockMvc.perform(post("/api/staff/purchase-receipts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "items":[{"variantId":%d,"quantity":3,"unitCost":800000.00}]
                                }
                                """.formatted(variant.getId())))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Number cancelledReceiptId = JsonPath.read(cancelledDraft, "$.id");
        mockMvc.perform(patch("/api/staff/purchase-receipts/{id}/cancel", cancelledReceiptId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertEquals(9, variantRepository.findById(variant.getId()).orElseThrow().getStock());
        assertEquals(
                UserRole.EMPLOYEE,
                accountUserRepository.findByEmailIgnoreCase(employeeEmail).orElseThrow().getRole());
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
