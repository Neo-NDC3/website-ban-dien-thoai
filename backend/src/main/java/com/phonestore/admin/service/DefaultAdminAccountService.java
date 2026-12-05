package com.phonestore.admin.service;

import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.admin.dto.AdminUserResponse;
import com.phonestore.admin.dto.CreateEmployeeRequest;
import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;

@Service
@Transactional(readOnly = true)
public class DefaultAdminAccountService implements AdminAccountService {

    private final AccountUserRepository accountUserRepository;
    private final PasswordEncoder passwordEncoder;

    public DefaultAdminAccountService(
            AccountUserRepository accountUserRepository,
            PasswordEncoder passwordEncoder) {
        this.accountUserRepository = accountUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public List<AdminUserResponse> getUsers(UserRole role) {
        List<AccountUser> users = role == null
                ? accountUserRepository.findAllByOrderByCreatedAtDesc()
                : accountUserRepository.findAllByRoleOrderByCreatedAtDesc(role);
        return users.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public AdminUserResponse createEmployee(CreateEmployeeRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (accountUserRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        AccountUser employee = accountUserRepository.save(new AccountUser(
                request.fullName().trim(),
                email,
                passwordEncoder.encode(request.password()),
                UserRole.EMPLOYEE));
        return toResponse(employee);
    }

    @Override
    @Transactional
    public AdminUserResponse setUserActive(Long userId, boolean active, String adminEmail) {
        AccountUser user = accountUserRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
        if (!active && user.getEmail().equalsIgnoreCase(adminEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Administrators cannot deactivate their own account");
        }
        user.setActive(active);
        return toResponse(user);
    }

    private AdminUserResponse toResponse(AccountUser user) {
        return new AdminUserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt());
    }
}
