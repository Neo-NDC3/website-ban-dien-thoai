package com.phonestore.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class JwtAuthenticationHttpIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private AccountUserRepository accountUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void authenticatedPostPreservesValidationErrorInsteadOfReturningUnauthorized() {
        String suffix = UUID.randomUUID().toString();
        String email = "http-admin-" + suffix + "@example.invalid";
        String password = "secure-admin-password-123";
        AccountUser user = accountUserRepository.saveAndFlush(new AccountUser(
                "HTTP Admin", email, passwordEncoder.encode(password), UserRole.ADMIN));

        try {
            ResponseEntity<Map> loginResponse = restTemplate.postForEntity(
                    "/api/auth/login",
                    Map.of("email", email, "password", password),
                    Map.class);
            assertEquals(HttpStatus.OK, loginResponse.getStatusCode());
            assertNotNull(loginResponse.getBody());

            String accessToken = (String) loginResponse.getBody().get("accessToken");
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(accessToken);

            ResponseEntity<String> productsResponse = restTemplate.exchange(
                    "/api/admin/products",
                    HttpMethod.GET,
                    new HttpEntity<>(null, headers),
                    String.class);
            assertEquals(HttpStatus.OK, productsResponse.getStatusCode());

            ResponseEntity<String> invalidBrandResponse = restTemplate.exchange(
                    "/api/admin/brands",
                    HttpMethod.POST,
                    new HttpEntity<>(Map.of(), headers),
                    String.class);
            assertEquals(HttpStatus.BAD_REQUEST, invalidBrandResponse.getStatusCode());
        } finally {
            accountUserRepository.delete(user);
        }
    }
}
