package com.phonestore.admin.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.phonestore.admin.dto.ActiveRequest;
import com.phonestore.admin.dto.AdminUserResponse;
import com.phonestore.admin.dto.CreateEmployeeRequest;
import com.phonestore.admin.service.AdminAccountService;
import com.phonestore.auth.model.UserRole;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin")
public class AdminAccountController {

    private final AdminAccountService adminAccountService;

    public AdminAccountController(AdminAccountService adminAccountService) {
        this.adminAccountService = adminAccountService;
    }

    @GetMapping("/users")
    public List<AdminUserResponse> getUsers(@RequestParam(required = false) UserRole role) {
        return adminAccountService.getUsers(role);
    }

    @PostMapping("/employees")
    public ResponseEntity<AdminUserResponse> createEmployee(@Valid @RequestBody CreateEmployeeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminAccountService.createEmployee(request));
    }

    @PatchMapping("/users/{userId}/active")
    public AdminUserResponse setUserActive(
            @PathVariable Long userId,
            @AuthenticationPrincipal UserDetails admin,
            @Valid @RequestBody ActiveRequest request) {
        return adminAccountService.setUserActive(userId, request.active(), admin.getUsername());
    }
}
