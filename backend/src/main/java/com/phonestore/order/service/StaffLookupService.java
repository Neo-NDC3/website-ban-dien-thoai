package com.phonestore.order.service;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;
import com.phonestore.catalog.repository.ProductVariantRepository;
import com.phonestore.order.dto.StaffCustomerResponse;
import com.phonestore.order.dto.StaffVariantResponse;

@Service
@Transactional(readOnly = true)
public class StaffLookupService {

    private final AccountUserRepository accountUserRepository;
    private final ProductVariantRepository productVariantRepository;

    public StaffLookupService(
            AccountUserRepository accountUserRepository,
            ProductVariantRepository productVariantRepository) {
        this.accountUserRepository = accountUserRepository;
        this.productVariantRepository = productVariantRepository;
    }

    public List<StaffVariantResponse> getActiveVariants() {
        return productVariantRepository.findAllActiveForStaff().stream()
                .map(variant -> new StaffVariantResponse(
                        variant.getId(),
                        variant.getProduct().getName(),
                        variant.getSku(),
                        variant.getColor(),
                        variant.getStorage(),
                        variant.getPrice(),
                        variant.getStock()))
                .toList();
    }

    public List<StaffCustomerResponse> searchCustomers(String query) {
        String normalizedQuery = query == null ? "" : query.trim();
        if (normalizedQuery.length() < 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search text must contain at least 2 characters");
        }
        return accountUserRepository.searchActiveCustomers(
                        UserRole.CUSTOMER, normalizedQuery, PageRequest.of(0, 20))
                .stream()
                .map(customer -> new StaffCustomerResponse(
                        customer.getId(),
                        customer.getFullName(),
                        customer.getEmail(),
                        customer.getPhone()))
                .toList();
    }
}
