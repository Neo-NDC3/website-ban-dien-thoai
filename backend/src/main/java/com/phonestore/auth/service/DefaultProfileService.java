package com.phonestore.auth.service;

import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.dto.UpdateProfileRequest;
import com.phonestore.auth.dto.UserResponse;
import com.phonestore.auth.repository.AccountUserRepository;

@Service
@Transactional(readOnly = true)
public class DefaultProfileService implements ProfileService {

    private final AccountUserRepository accountUserRepository;

    public DefaultProfileService(AccountUserRepository accountUserRepository) {
        this.accountUserRepository = accountUserRepository;
    }

    @Override
    public UserResponse getProfile(String email) {
        return toResponse(findAccount(email));
    }

    @Override
    @Transactional
    public UserResponse updateProfile(String email, UpdateProfileRequest request) {
        var account = findAccount(email);
        String phone = request.phone() == null || request.phone().isBlank() ? null : request.phone().trim();
        String shippingAddress = request.defaultShippingAddress() == null
                ? account.getDefaultShippingAddress()
                : request.defaultShippingAddress().isBlank() ? null : request.defaultShippingAddress().trim();
        account.updateProfile(request.fullName().trim(), phone, shippingAddress);
        return toResponse(account);
    }

    private com.phonestore.auth.model.AccountUser findAccount(String email) {
        return accountUserRepository.findByEmailIgnoreCase(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found"));
    }

    private UserResponse toResponse(com.phonestore.auth.model.AccountUser account) {
        return new UserResponse(
                account.getId(),
                account.getFullName(),
                account.getEmail(),
                account.getPhone(),
                account.getRole().name(),
                account.getDefaultShippingAddress());
    }
}
