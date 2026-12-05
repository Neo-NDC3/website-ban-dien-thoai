package com.phonestore.admin.service;

import java.util.List;

import com.phonestore.admin.dto.AdminUserResponse;
import com.phonestore.admin.dto.CreateEmployeeRequest;
import com.phonestore.auth.model.UserRole;

public interface AdminAccountService {

    List<AdminUserResponse> getUsers(UserRole role);

    AdminUserResponse createEmployee(CreateEmployeeRequest request);

    AdminUserResponse setUserActive(Long userId, boolean active, String adminEmail);
}
