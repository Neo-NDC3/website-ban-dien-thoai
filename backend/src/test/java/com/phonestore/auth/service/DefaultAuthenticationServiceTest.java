package com.phonestore.auth.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.dto.LoginRequest;
import com.phonestore.auth.dto.RegisterRequest;
import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultAuthenticationServiceTest {

    @Mock
    private AccountUserRepository accountUserRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @Test
    void registrationNormalizesEmailHashesPasswordAndAssignsCustomerRole() {
        when(accountUserRepository.existsByEmailIgnoreCase("customer@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secure-pass-123")).thenReturn("$2a$12$hashed-password");
        when(accountUserRepository.save(any(AccountUser.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(any(), any())).thenReturn("jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(86400L);
        var service = new DefaultAuthenticationService(
                accountUserRepository, passwordEncoder, authenticationManager, jwtService);

        var result = service.register(new RegisterRequest(
                " Test Customer ", " CUSTOMER@EXAMPLE.COM ", "secure-pass-123"));

        ArgumentCaptor<AccountUser> accountCaptor = ArgumentCaptor.forClass(AccountUser.class);
        verify(accountUserRepository).save(accountCaptor.capture());
        assertEquals("Test Customer", accountCaptor.getValue().getFullName());
        assertEquals("customer@example.com", accountCaptor.getValue().getEmail());
        assertEquals("$2a$12$hashed-password", accountCaptor.getValue().getPasswordHash());
        assertEquals(UserRole.CUSTOMER, accountCaptor.getValue().getRole());
        assertEquals("jwt-token", result.accessToken());
    }

    @Test
    void registrationRejectsDuplicateEmail() {
        when(accountUserRepository.existsByEmailIgnoreCase("customer@example.com")).thenReturn(true);
        var service = new DefaultAuthenticationService(
                accountUserRepository, passwordEncoder, authenticationManager, jwtService);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.register(new RegisterRequest(
                        "Test Customer", "customer@example.com", "secure-pass-123")));

        assertEquals(409, exception.getStatusCode().value());
    }

    @Test
    void loginAuthenticatesAgainstStoredAccountAndIssuesToken() {
        AccountUser account = new AccountUser(
                "Test Customer", "customer@example.com", "$2a$12$hashed-password", UserRole.CUSTOMER);
        var principal = User.withUsername("customer@example.com")
                .password(account.getPasswordHash())
                .authorities("ROLE_CUSTOMER")
                .build();
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal, null, principal.getAuthorities());
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(accountUserRepository.findByEmailIgnoreCase("customer@example.com"))
                .thenReturn(java.util.Optional.of(account));
        when(jwtService.generateToken(principal, UserRole.CUSTOMER)).thenReturn("jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(86400L);
        var service = new DefaultAuthenticationService(
                accountUserRepository, passwordEncoder, authenticationManager, jwtService);

        var result = service.login(new LoginRequest(" CUSTOMER@EXAMPLE.COM ", "secure-pass-123"));

        assertEquals("jwt-token", result.accessToken());
        assertEquals("CUSTOMER", result.user().role());
        verify(authenticationManager).authenticate(any(Authentication.class));
    }
}
