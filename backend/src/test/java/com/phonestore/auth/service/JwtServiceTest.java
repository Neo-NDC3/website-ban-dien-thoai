package com.phonestore.auth.service;

import java.security.SecureRandom;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;

import com.phonestore.auth.model.UserRole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    @Test
    void issuedTokenContainsAccountAndRoleAndExpires() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        JwtService jwtService = new JwtService(Base64.getEncoder().encodeToString(key), 600);
        var user = User.withUsername("customer@example.com")
                .password("not-used")
                .authorities("ROLE_CUSTOMER")
                .build();

        var claims = jwtService.parseClaims(jwtService.generateToken(user, UserRole.CUSTOMER));

        assertEquals("customer@example.com", claims.getSubject());
        assertEquals("CUSTOMER", claims.get("role"));
        assertTrue(claims.getExpiration().after(claims.getIssuedAt()));
    }
}
