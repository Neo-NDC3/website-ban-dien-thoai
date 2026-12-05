package com.phonestore.auth.service;

import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.dto.AuthResponse;
import com.phonestore.auth.dto.LoginRequest;
import com.phonestore.auth.dto.RegisterRequest;
import com.phonestore.auth.dto.UserResponse;
import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;

@Service
public class DefaultAuthenticationService implements AuthenticationService {

    private final AccountUserRepository accountUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public DefaultAuthenticationService(
            AccountUserRepository accountUserRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService) {
        this.accountUserRepository = accountUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (accountUserRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }

        AccountUser account = accountUserRepository.save(new AccountUser(
                request.fullName().trim(),
                email,
                passwordEncoder.encode(request.password()),
                UserRole.CUSTOMER));
        UserDetails userDetails = org.springframework.security.core.userdetails.User
                .withUsername(account.getEmail())
                .password(account.getPasswordHash())
                .authorities("ROLE_CUSTOMER")
                .build();

        return createResponse(account, jwtService.generateToken(userDetails, account.getRole()));
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(email, request.password()));
        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        AccountUser account = accountUserRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        return createResponse(account, jwtService.generateToken(userDetails, account.getRole()));
    }

    private AuthResponse createResponse(AccountUser account, String token) {
        return new AuthResponse(
                token,
                "Bearer",
                jwtService.getExpirationSeconds(),
                new UserResponse(
                        account.getId(),
                        account.getFullName(),
                        account.getEmail(),
                        account.getPhone(),
                        account.getRole().name(),
                        account.getDefaultShippingAddress()));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
