package com.phonestore.auth.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.phonestore.auth.dto.UpdateProfileRequest;
import com.phonestore.auth.dto.UserResponse;
import com.phonestore.auth.service.ProfileService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/customer/profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public UserResponse getProfile(@AuthenticationPrincipal UserDetails user) {
        return profileService.getProfile(user.getUsername());
    }

    @PutMapping
    public UserResponse updateProfile(
            @AuthenticationPrincipal UserDetails user,
            @Valid @RequestBody UpdateProfileRequest request) {
        return profileService.updateProfile(user.getUsername(), request);
    }
}
