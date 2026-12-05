package com.phonestore.auth.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.phonestore.auth.dto.PasswordResetConfirmRequest;
import com.phonestore.auth.dto.PasswordResetRequest;
import com.phonestore.auth.dto.PasswordResetResponse;
import com.phonestore.auth.service.PasswordResetService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth/password-reset")
public class PasswordResetController {

    private final PasswordResetService passwordResetService;

    public PasswordResetController(PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/request")
    public PasswordResetResponse request(@Valid @RequestBody PasswordResetRequest request) {
        return new PasswordResetResponse(passwordResetService.requestReset(request.email()));
    }

    @PostMapping("/confirm")
    public ResponseEntity<PasswordResetResponse> confirm(
            @Valid @RequestBody PasswordResetConfirmRequest request) {
        passwordResetService.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.ok(new PasswordResetResponse("Đặt lại mật khẩu thành công. Hãy đăng nhập lại."));
    }
}
