package com.phonestore.auth.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.phonestore.auth.service.JwtService;
import com.phonestore.auth.service.PasswordResetService;
import com.phonestore.config.SecurityConfig;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PasswordResetController.class)
@Import(SecurityConfig.class)
class PasswordResetControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PasswordResetService passwordResetService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void resetRequestIsPublicAndIgnoresAnExpiredBearerToken() throws Exception {
        when(passwordResetService.requestReset("user@example.com"))
                .thenReturn("Nếu email có tài khoản, hướng dẫn đặt lại mật khẩu sẽ được gửi.");

        mockMvc.perform(post("/api/auth/password-reset/request")
                        .header("Authorization", "Bearer expired-token")
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"user@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Nếu email có tài khoản, hướng dẫn đặt lại mật khẩu sẽ được gửi."));

        verify(passwordResetService).requestReset("user@example.com");
    }

    @Test
    void resetRequestRejectsInvalidEmail() throws Exception {
        mockMvc.perform(post("/api/auth/password-reset/request")
                        .contentType(APPLICATION_JSON)
                .content("{\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(passwordResetService);
    }

    @Test
    void resetConfirmRejectsTooShortPassword() throws Exception {
        mockMvc.perform(post("/api/auth/password-reset/confirm")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"token":"valid-token","newPassword":"short"}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(passwordResetService);
    }
}
