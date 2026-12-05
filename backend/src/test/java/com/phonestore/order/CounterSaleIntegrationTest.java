package com.phonestore.order;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CounterSaleIntegrationTest {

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
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String employeeToken;
    private String customerToken;
    private String customerEmail;
    private Long customerId;
    private Long variantId;

    @BeforeEach
    void setUp() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String employeeEmail = "counter-employee-" + suffix + "@example.invalid";
        String employeePassword = "secure-employee-password-123";
        accountUserRepository.saveAndFlush(new AccountUser(
                "Counter Employee", employeeEmail, passwordEncoder.encode(employeePassword), UserRole.EMPLOYEE));
        employeeToken = login(employeeEmail, employeePassword);

        customerEmail = "counter-customer-" + suffix + "@example.invalid";
        String customerPassword = "secure-customer-password-123";
        String customerRegistration = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName":"Counter Customer",
                                  "email":"%s",
                                  "password":"%s"
                                }
                                """.formatted(customerEmail, customerPassword)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        customerId = accountUserRepository.findByEmailIgnoreCase(customerEmail).orElseThrow().getId();
        customerToken = JsonPath.read(customerRegistration, "$.accessToken");

        Brand brand = brandRepository.saveAndFlush(new Brand("Counter Brand " + suffix, "counter-brand-" + suffix));
        Category category = categoryRepository.saveAndFlush(
                new Category("Counter Category " + suffix, "counter-category-" + suffix, null));
        Product product = productRepository.saveAndFlush(new Product(
                "Counter Phone " + suffix, "counter-phone-" + suffix, null, null, null, brand, category));
        variantId = productVariantRepository.saveAndFlush(new ProductVariant(
                "COUNTER-" + suffix,
                "Black",
                "128GB",
                new BigDecimal("8000000.00"),
                null,
                2,
                product)).getId();
    }

    @Test
    void employeeCanSellForCashOrTransferAndStockIsReduced() throws Exception {
        mockMvc.perform(get("/api/staff/customers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .param("query", customerEmail))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(customerId));
        mockMvc.perform(get("/api/staff/variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/staff/sales")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId":%d,
                                  "recipientName":"Counter Customer",
                                  "phone":"0900000000",
                                  "paymentMethod":"CASH",
                                  "items":[{"variantId":%d,"quantity":1}]
                                }
                                """.formatted(customerId, variantId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.channel").value("COUNTER"))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.paymentMethod").value("CASH"))
                .andExpect(jsonPath("$.customerId").value(customerId))
                .andExpect(jsonPath("$.createdByEmployeeName").value("Counter Employee"))
                .andExpect(jsonPath("$.shippingAddress").value("Bán tại quầy"));

        mockMvc.perform(post("/api/staff/sales")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipientName":"Counter Customer",
                                  "phone":"0900000001",
                                  "paymentMethod":"BANK_TRANSFER",
                                  "items":[{"variantId":%d,"quantity":1}]
                                }
                                """.formatted(variantId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.channel").value("COUNTER"))
                .andExpect(jsonPath("$.paymentMethod").value("BANK_TRANSFER"))
                .andExpect(jsonPath("$.customerId").doesNotExist());

        assertEquals(0, productVariantRepository.findById(variantId).orElseThrow().getStock());
        mockMvc.perform(post("/api/staff/sales")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipientName":"Counter Customer",
                                  "phone":"0900000000",
                                  "paymentMethod":"CASH",
                                  "items":[{"variantId":%d,"quantity":1}]
                                }
                                """.formatted(variantId)))
                .andExpect(status().isForbidden());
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
