package com.phonestore.support.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.phonestore.support.dto.SupportMessageRequest;
import com.phonestore.support.dto.SupportMessageResponse;
import com.phonestore.support.dto.SupportThreadResponse;
import com.phonestore.support.service.SupportChatService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;

@Validated
@RestController
@RequestMapping("/api/support")
public class SupportChatController {

    private final SupportChatService supportChatService;

    public SupportChatController(SupportChatService supportChatService) {
        this.supportChatService = supportChatService;
    }

    @GetMapping("/messages")
    public List<SupportMessageResponse> getMyMessages(@AuthenticationPrincipal UserDetails user) {
        return supportChatService.getMyMessages(user.getUsername());
    }

    @PostMapping("/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public SupportMessageResponse sendCustomerMessage(
            @AuthenticationPrincipal UserDetails user,
            @Valid @RequestBody SupportMessageRequest request) {
        return supportChatService.sendCustomerMessage(user.getUsername(), request);
    }

    @GetMapping("/threads")
    public List<SupportThreadResponse> getAdminThreads(@AuthenticationPrincipal UserDetails user) {
        return supportChatService.getAdminThreads(user.getUsername());
    }

    @GetMapping("/threads/{customerId}/messages")
    public List<SupportMessageResponse> getThreadMessages(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable @Min(1) Long customerId) {
        return supportChatService.getThreadMessages(user.getUsername(), customerId);
    }

    @PostMapping("/threads/{customerId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public SupportMessageResponse sendAdminReply(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable @Min(1) Long customerId,
            @Valid @RequestBody SupportMessageRequest request) {
        return supportChatService.sendAdminReply(user.getUsername(), customerId, request);
    }
}
