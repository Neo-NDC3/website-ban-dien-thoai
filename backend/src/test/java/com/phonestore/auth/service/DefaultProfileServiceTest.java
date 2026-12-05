package com.phonestore.auth.service;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.phonestore.auth.dto.UpdateProfileRequest;
import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultProfileServiceTest {

    @Mock
    private AccountUserRepository accountUserRepository;

    @Test
    void updateProfileSavesTrimmedDefaultShippingAddress() {
        AccountUser account = new AccountUser(
                "Test Customer", "customer@example.com", "password-hash", UserRole.CUSTOMER);
        when(accountUserRepository.findByEmailIgnoreCase("customer@example.com"))
                .thenReturn(Optional.of(account));
        var service = new DefaultProfileService(accountUserRepository);

        var result = service.updateProfile(
                " customer@example.com ",
                new UpdateProfileRequest(
                        " Test Customer ",
                        "0901234567",
                        "  123 Main Street, Hanoi  "));

        assertEquals("123 Main Street, Hanoi", result.defaultShippingAddress());
        assertEquals("123 Main Street, Hanoi", account.getDefaultShippingAddress());
        verify(accountUserRepository).findByEmailIgnoreCase("customer@example.com");
    }

    @Test
    void updateProfileCanClearDefaultShippingAddress() {
        AccountUser account = new AccountUser(
                "Test Customer", "customer@example.com", "password-hash", UserRole.CUSTOMER);
        when(accountUserRepository.findByEmailIgnoreCase("customer@example.com"))
                .thenReturn(Optional.of(account));
        account.updateProfile("Test Customer", null, "123 Main Street, Hanoi");
        var service = new DefaultProfileService(accountUserRepository);

        var result = service.updateProfile(
                "customer@example.com",
                new UpdateProfileRequest("Test Customer", null, "  "));

        assertNull(result.defaultShippingAddress());
        assertNull(account.getDefaultShippingAddress());
    }
}
