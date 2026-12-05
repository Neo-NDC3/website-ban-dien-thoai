package com.phonestore.admin;

import java.math.BigDecimal;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;
import com.phonestore.catalog.model.Brand;
import com.phonestore.catalog.model.Category;
import com.phonestore.catalog.model.Product;
import com.phonestore.catalog.model.ProductType;
import com.phonestore.catalog.model.ProductVariant;
import com.phonestore.catalog.repository.BrandRepository;
import com.phonestore.catalog.repository.CategoryRepository;
import com.phonestore.catalog.repository.ProductRepository;
import com.phonestore.catalog.repository.ProductVariantRepository;
import com.phonestore.admin.service.ProductImageStorageService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountUserRepository accountUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductImageStorageService imageStorage;

    @Test
    void catalogFiltersAccessoriesSeparatelyFromPhones() throws Exception {
        String suffix = UUID.randomUUID().toString();
        Brand brand = brandRepository.saveAndFlush(new Brand("Catalog Brand " + suffix, "catalog-brand-" + suffix));
        Category category = categoryRepository.saveAndFlush(
                new Category("Catalog Category " + suffix, "catalog-category-" + suffix, null));
        Product phone = productRepository.saveAndFlush(new Product(
                "Catalog Phone " + suffix, "catalog-phone-" + suffix, null, null, null,
                brand, category, ProductType.PHONE));
        Product accessory = productRepository.saveAndFlush(new Product(
                "Catalog Accessory " + suffix, "catalog-accessory-" + suffix, null, null, null,
                brand, category, ProductType.ACCESSORY));
        productVariantRepository.saveAndFlush(new ProductVariant(
                "PHONE-" + suffix, "Black", "128GB", new BigDecimal("10000000.00"), null, 2, phone));
        productVariantRepository.saveAndFlush(new ProductVariant(
                "ACCESSORY-" + suffix, "Black", "20W USB-C", new BigDecimal("250000.00"), null, 5, accessory));

        mockMvc.perform(get("/api/products")
                        .param("productType", "ACCESSORY")
                        .param("keyword", suffix)
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].productType").value("ACCESSORY"))
                .andExpect(jsonPath("$.content[0].name").value(accessory.getName()));
        mockMvc.perform(get("/api/products")
                        .param("productType", "PHONE")
                        .param("keyword", suffix)
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].productType").value("PHONE"))
                .andExpect(jsonPath("$.content[0].name").value(phone.getName()));
    }

    @Test
    void adminCanCreateProductWithUploadedImageAndImageIsPubliclyServed() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String adminEmail = "image-admin-" + suffix + "@example.invalid";
        String adminPassword = "secure-admin-password-123";
        accountUserRepository.saveAndFlush(new AccountUser(
                "Image Admin", adminEmail, passwordEncoder.encode(adminPassword), UserRole.ADMIN));
        String adminToken = login(adminEmail, adminPassword);
        Number brandId = JsonPath.read(mockMvc.perform(post("/api/admin/brands")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Image Brand %s","slug":"image-brand-%s"}
                                """.formatted(suffix, suffix)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString(), "$.id");
        Number categoryId = JsonPath.read(mockMvc.perform(post("/api/admin/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Image Category %s","slug":"image-category-%s"}
                                """.formatted(suffix, suffix)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString(), "$.id");
        MockMultipartFile productPart = new MockMultipartFile(
                "product",
                "",
                MediaType.APPLICATION_JSON_VALUE,
                """
                        {
                          "name":"Uploaded Phone",
                          "slug":"uploaded-phone-%s",
                          "productType":"ACCESSORY",
                          "brandId":%d,
                          "categoryId":%d
                        }
                        """.formatted(suffix, brandId.longValue(), categoryId.longValue())
                        .getBytes(StandardCharsets.UTF_8));
        MockMultipartFile imagePart = new MockMultipartFile(
                "image", "phone.png", MediaType.IMAGE_PNG_VALUE, createPng());

        String productResponse = mockMvc.perform(multipart("/api/admin/products")
                        .file(productPart)
                        .file(imagePart)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productType").value("ACCESSORY"))
                .andExpect(jsonPath("$.imageUrl").value(org.hamcrest.Matchers.startsWith(
                        "/api/uploads/images/")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String imageUrl = JsonPath.read(productResponse, "$.imageUrl");
        Number productId = JsonPath.read(productResponse, "$.id");
        String updatedImageUrl = null;

        try {
            mockMvc.perform(get(imageUrl))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG));

            MockMultipartFile updatedProductPart = new MockMultipartFile(
                    "product",
                    "",
                    MediaType.APPLICATION_JSON_VALUE,
                    """
                            {
                              "name":"Updated Uploaded Phone",
                              "slug":"uploaded-phone-updated-%s",
                              "productType":"ACCESSORY",
                              "brandId":%d,
                              "categoryId":%d
                            }
                            """.formatted(suffix, brandId.longValue(), categoryId.longValue())
                            .getBytes(StandardCharsets.UTF_8));
            MockMultipartFile updatedImagePart = new MockMultipartFile(
                    "image", "updated-phone.png", MediaType.IMAGE_PNG_VALUE, createPng());
            String updatedProductResponse = mockMvc.perform(multipart(
                                    "/api/admin/products/{id}", productId.longValue())
                            .file(updatedProductPart)
                            .file(updatedImagePart)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                            .with(request -> {
                                request.setMethod("PUT");
                                return request;
                            }))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Updated Uploaded Phone"))
                    .andExpect(jsonPath("$.imageUrl").value(org.hamcrest.Matchers.not(imageUrl)))
                    .andExpect(jsonPath("$.imageUrl").value(org.hamcrest.Matchers.startsWith(
                            "/api/uploads/images/")))
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            updatedImageUrl = JsonPath.read(updatedProductResponse, "$.imageUrl");
            mockMvc.perform(get(updatedImageUrl))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG));
        } finally {
            Path imageDirectory = Path.of(URI.create(imageStorage.getResourceLocation()));
            String filename = imageUrl.substring(imageUrl.lastIndexOf('/') + 1);
            imageStorage.delete(new ProductImageStorageService.StoredImage(
                    imageUrl, imageDirectory.resolve(filename)));
            if (updatedImageUrl != null) {
                String updatedFilename = updatedImageUrl.substring(updatedImageUrl.lastIndexOf('/') + 1);
                imageStorage.delete(new ProductImageStorageService.StoredImage(
                        updatedImageUrl, imageDirectory.resolve(updatedFilename)));
            }
        }
    }

    @Test
    void adminCanManageCatalogOrdersAndRevenueWhileCustomersAreBlocked() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String adminEmail = "admin-" + suffix + "@example.invalid";
        String adminPassword = "secure-admin-password-123";
        accountUserRepository.saveAndFlush(new AccountUser(
                "Integration Admin", adminEmail, passwordEncoder.encode(adminPassword), UserRole.ADMIN));
        String adminToken = login(adminEmail, adminPassword);
        String year = String.valueOf(java.time.Year.now().getValue());
        String baselineRevenueReport = mockMvc.perform(get("/api/admin/stats/revenue")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .param("year", year))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        BigDecimal baselineRevenue = new BigDecimal(
                JsonPath.read(baselineRevenueReport, "$.totalRevenue").toString());
        int baselineOrderCount = ((Number) JsonPath.read(baselineRevenueReport, "$.totalOrders")).intValue();
        String baselineOrders = mockMvc.perform(get("/api/admin/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        int baselineAdminOrderCount = ((Number) JsonPath.read(baselineOrders, "$.length()")).intValue();
        String customerEmail = "customer-" + suffix + "@example.invalid";
        String customerPassword = "secure-customer-password-123";
        String customerRegistration = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Integration Customer",
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(customerEmail, customerPassword)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String customerToken = JsonPath.read(customerRegistration, "$.accessToken");

        mockMvc.perform(get("/api/admin/brands"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/brands")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        String brandResponse = mockMvc.perform(post("/api/admin/brands")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Admin Brand %s","slug":"admin-brand-%s"}
                                """.formatted(suffix, suffix)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String categoryResponse = mockMvc.perform(post("/api/admin/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Admin Category %s","slug":"admin-category-%s"}
                                """.formatted(suffix, suffix)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Number brandId = JsonPath.read(brandResponse, "$.id");
        Number categoryId = JsonPath.read(categoryResponse, "$.id");

        String productResponse = mockMvc.perform(post("/api/admin/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name":"Admin Phone %s",
                                  "slug":"admin-phone-%s",
                                  "brandId":%d,
                                  "categoryId":%d
                                }
                                """.formatted(suffix, suffix, brandId.longValue(), categoryId.longValue())))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Number productId = JsonPath.read(productResponse, "$.id");
        String variantResponse = mockMvc.perform(post("/api/admin/products/{productId}/variants", productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sku":"ADMIN-SKU-%s",
                                  "color":"Black",
                                  "storage":"128GB",
                                  "price":1250000.00,
                                  "stock":2
                                }
                                """.formatted(suffix)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.variants[0].stock").value(2))
                .andReturn()
                .getResponse()
                .getContentAsString();
        Number variantId = JsonPath.read(variantResponse, "$.variants[0].id");

        String orderResponse = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipientName":"Integration Customer",
                                  "phone":"0900000000",
                                  "shippingAddress":"3 Admin Test Street",
                                  "items":[{"variantId":%d,"quantity":1}]
                                }
                                """.formatted(variantId.longValue())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statusHistory.length()").value(1))
                .andReturn()
                .getResponse()
                .getContentAsString();
        Number orderId = JsonPath.read(orderResponse, "$.id");

        mockMvc.perform(patch("/api/admin/orders/{orderId}/status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.statusHistory.length()").value(2));
        mockMvc.perform(patch("/api/admin/orders/{orderId}/status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.statusHistory.length()").value(3));
        assertEquals(2, productVariantRepository.findById(variantId.longValue()).orElseThrow().getStock());
        mockMvc.perform(patch("/api/admin/orders/{orderId}/status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusHistory.length()").value(3));
        assertEquals(2, productVariantRepository.findById(variantId.longValue()).orElseThrow().getStock());
        mockMvc.perform(get("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].statusHistory.length()").value(3));

        String deliveredOrder = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipientName":"Integration Customer",
                                  "phone":"0900000000",
                                  "shippingAddress":"3 Admin Test Street",
                                  "items":[{"variantId":%d,"quantity":1}]
                                }
                                """.formatted(variantId.longValue())))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Number deliveredOrderId = JsonPath.read(deliveredOrder, "$.id");
        for (String nextStatus : new String[] {"CONFIRMED", "SHIPPED"}) {
            mockMvc.perform(patch("/api/admin/orders/{orderId}/status", deliveredOrderId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status":"%s"}
                                    """.formatted(nextStatus)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(nextStatus));
        }
        mockMvc.perform(post("/api/orders/{orderId}/confirm-delivery", deliveredOrderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.statusHistory.length()").value(4));
        String adminOrdersAfterDeliveryConfirmation = mockMvc.perform(get("/api/admin/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<Map<String, Object>> adminOrders = JsonPath.read(adminOrdersAfterDeliveryConfirmation, "$");
        String adminVisibleStatus = adminOrders.stream()
                .filter(order -> ((Number) order.get("id")).longValue() == deliveredOrderId.longValue())
                .map(order -> (String) order.get("status"))
                .findFirst()
                .orElseThrow();
        assertEquals("DELIVERED", adminVisibleStatus);

        String pendingOrder = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipientName":"Integration Customer",
                                  "phone":"0900000000",
                                  "shippingAddress":"3 Admin Test Street",
                                  "items":[{"variantId":%d,"quantity":1}]
                                }
                                """.formatted(variantId.longValue())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        Number pendingOrderId = JsonPath.read(pendingOrder, "$.id");
        mockMvc.perform(post("/api/orders/{orderId}/cancel", pendingOrderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.statusHistory.length()").value(2));
        assertEquals(1, productVariantRepository.findById(variantId.longValue()).orElseThrow().getStock());
        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipientName":"Integration Customer",
                                  "phone":"0900000000",
                                  "shippingAddress":"3 Admin Test Street",
                                  "items":[{"variantId":%d,"quantity":1}]
                                }
                                """.formatted(variantId.longValue())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(get("/api/admin/stats/revenue")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .param("year", year))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRevenue")
                        .value(baselineRevenue.add(new BigDecimal("1250000.00")).doubleValue()))
                .andExpect(jsonPath("$.totalOrders").value(baselineOrderCount + 1))
                .andExpect(jsonPath("$.months.length()").value(12));
        mockMvc.perform(get("/api/admin/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(baselineAdminOrderCount + 4));
    }

    @Test
    void adminCanCreateEmployeesAndManageProfilesAndActiveAccounts() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String adminEmail = "profile-admin-" + suffix + "@example.invalid";
        String adminPassword = "secure-admin-password-123";
        accountUserRepository.saveAndFlush(new AccountUser(
                "Profile Admin", adminEmail, passwordEncoder.encode(adminPassword), UserRole.ADMIN));
        String adminToken = login(adminEmail, adminPassword);
        String employeeEmail = "employee-" + suffix + "@example.invalid";
        String employeePassword = "secure-employee-password-123";

        String employeeResponse = mockMvc.perform(post("/api/admin/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName":"PhoneStore Employee",
                                  "email":"%s",
                                  "password":"%s"
                                }
                                """.formatted(employeeEmail, employeePassword)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        Number employeeId = JsonPath.read(employeeResponse, "$.id");
        String employeeToken = login(employeeEmail, employeePassword);

        mockMvc.perform(get("/api/admin/users?role=EMPLOYEE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value(employeeEmail));
        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/customer/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Updated Employee","phone":"+84901234567"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Updated Employee"))
                .andExpect(jsonPath("$.phone").value("+84901234567"))
                .andExpect(jsonPath("$.email").value(employeeEmail));
        mockMvc.perform(put("/api/customer/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Updated Employee","phone":"bad"}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/admin/users/{userId}/active", employeeId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(get("/api/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(employeeEmail, employeePassword)))
                .andExpect(status().isUnauthorized());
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

    private byte[] createPng() throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
