package com.phonestore.catalog.controller;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import com.phonestore.catalog.dto.PageResponse;
import com.phonestore.catalog.dto.ProductResponse;
import com.phonestore.catalog.model.ProductType;
import com.phonestore.catalog.service.ProductCatalogService;
import com.phonestore.auth.service.JwtService;
import com.phonestore.config.SecurityConfig;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductCatalogController.class)
@Import(SecurityConfig.class)
class ProductCatalogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductCatalogService productCatalogService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void productSearchIsPublicAndPassesFiltersToService() throws Exception {
        when(productCatalogService.getProducts(
                eq("iphone"),
                eq(2L),
                isNull(),
                eq(ProductType.ACCESSORY),
                eq(new BigDecimal("1000000")),
                isNull(),
                eq(1),
                eq(8),
                eq("price-asc")))
                .thenReturn(new PageResponse<ProductResponse>(List.of(), 1, 8, 0, 0));

        mockMvc.perform(get("/api/products")
                        .param("keyword", "iphone")
                        .param("brandId", "2")
                        .param("productType", "ACCESSORY")
                        .param("minPrice", "1000000")
                        .param("page", "1")
                        .param("size", "8")
                        .param("sort", "price-asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.page").value(1));

        verify(productCatalogService).getProducts(
                "iphone", 2L, null, ProductType.ACCESSORY, new BigDecimal("1000000"), null, 1, 8, "price-asc");
    }

    @Test
    void searchRejectsInvalidPageSize() throws Exception {
        mockMvc.perform(get("/api/products").param("size", "101"))
                .andExpect(status().isBadRequest());
    }
}
