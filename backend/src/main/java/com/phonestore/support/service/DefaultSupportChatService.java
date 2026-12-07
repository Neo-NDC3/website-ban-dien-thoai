package com.phonestore.support.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;
import com.phonestore.notification.service.NotificationService;
import com.phonestore.support.dto.SupportMessageRequest;
import com.phonestore.support.dto.SupportMessageResponse;
import com.phonestore.support.dto.SupportThreadResponse;
import com.phonestore.support.model.SupportMessage;
import com.phonestore.support.repository.SupportMessageRepository;

@Service
@Transactional(readOnly = true)
public class DefaultSupportChatService implements SupportChatService {

    private final SupportMessageRepository supportMessageRepository;
    private final AccountUserRepository accountUserRepository;
    private final NotificationService notificationService;

    public DefaultSupportChatService(
            SupportMessageRepository supportMessageRepository,
            AccountUserRepository accountUserRepository,
            NotificationService notificationService) {
        this.supportMessageRepository = supportMessageRepository;
        this.accountUserRepository = accountUserRepository;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional
    public List<SupportMessageResponse> getMyMessages(String userEmail) {
        AccountUser customer = requireUser(userEmail);
        supportMessageRepository.markReadByCustomer(customer.getId());
        return supportMessageRepository.findByCustomerIdOrderByCreatedAtAsc(customer.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public SupportMessageResponse sendCustomerMessage(String userEmail, SupportMessageRequest request) {
        AccountUser customer = requireUser(userEmail);
        String imageUrl = normalizeImageUrl(request.imageUrl());
        String content = normalizeContent(request.content(), imageUrl);

        SupportMessage saved = supportMessageRepository.save(
                new SupportMessage(customer, customer, content, imageUrl, false, true));

        notificationService.notifyAdmins(
                "Tin nhắn hỗ trợ mới",
                customer.getFullName() + ": " + preview(content),
                "message",
                "#support?customerId=" + customer.getId(),
                customer.getId());

        return toResponse(saved);
    }

    @Override
    public List<SupportThreadResponse> getAdminThreads(String staffEmail) {
        requireStaffOrAdmin(staffEmail);
        List<SupportMessage> messages = supportMessageRepository.findAllByOrderByCreatedAtDesc();

        Map<Long, ThreadAccumulator> grouped = new LinkedHashMap<>();
        for (SupportMessage msg : messages) {
            AccountUser customer = msg.getCustomer();
            ThreadAccumulator acc = grouped.computeIfAbsent(customer.getId(), id -> new ThreadAccumulator(
                    customer.getId(),
                    customer.getFullName(),
                    customer.getEmail(),
                    msg.getContent(),
                    msg.getCreatedAt()));
            if (!msg.isReadByAdmin()) {
                acc.unreadCount++;
            }
        }

        return grouped.values().stream()
                .map(acc -> new SupportThreadResponse(
                        acc.customerId,
                        acc.customerName,
                        acc.customerEmail,
                        acc.unreadCount,
                        acc.lastMessage,
                        acc.lastMessageAt))
                .toList();
    }

    @Override
    @Transactional
    public List<SupportMessageResponse> getThreadMessages(String staffEmail, Long customerId) {
        requireStaffOrAdmin(staffEmail);
        requireCustomerById(customerId);
        supportMessageRepository.markReadByAdmin(customerId);
        return supportMessageRepository.findByCustomerIdOrderByCreatedAtAsc(customerId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public SupportMessageResponse sendAdminReply(
            String staffEmail,
            Long customerId,
            SupportMessageRequest request) {
        AccountUser staff = requireStaffOrAdmin(staffEmail);
        AccountUser customer = requireCustomerById(customerId);
        String imageUrl = normalizeImageUrl(request.imageUrl());
        String content = normalizeContent(request.content(), imageUrl);

        SupportMessage saved = supportMessageRepository.save(
                new SupportMessage(customer, staff, content, imageUrl, true, false));

        if (!customer.getId().equals(staff.getId())) {
            notificationService.notifyUser(
                    customer,
                    "Phản hồi từ hỗ trợ PhoneStore",
                    staff.getFullName() + ": " + preview(content),
                    "message",
                    "#support");
        }

        return toResponse(saved);
    }

    private AccountUser requireUser(String email) {
        return accountUserRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private AccountUser requireStaffOrAdmin(String email) {
        AccountUser user = requireUser(email);
        if (user.getRole() != UserRole.ADMIN && user.getRole() != UserRole.EMPLOYEE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Staff or admin access required");
        }
        return user;
    }

    private AccountUser requireCustomerById(Long customerId) {
        return accountUserRepository.findById(customerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found"));
    }

    private String normalizeImageUrl(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String normalizeContent(String raw, String imageUrl) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.isEmpty()) {
            if (imageUrl != null) {
                return "[Ảnh chuyển khoản / hóa đơn]";
            }
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng nhập nội dung tin nhắn");
        }
        return trimmed;
    }

    private String preview(String content) {
        return content.length() > 80 ? content.substring(0, 77) + "..." : content;
    }

    private SupportMessageResponse toResponse(SupportMessage msg) {
        AccountUser sender = msg.getSender();
        return new SupportMessageResponse(
                msg.getId(),
                msg.getCustomer().getId(),
                sender.getId(),
                sender.getFullName(),
                sender.getRole().name(),
                msg.getContent(),
                msg.getImageUrl(),
                msg.getCreatedAt());
    }

    private static final class ThreadAccumulator {
        final Long customerId;
        final String customerName;
        final String customerEmail;
        final String lastMessage;
        final java.time.Instant lastMessageAt;
        long unreadCount = 0;

        ThreadAccumulator(
                Long customerId,
                String customerName,
                String customerEmail,
                String lastMessage,
                java.time.Instant lastMessageAt) {
            this.customerId = customerId;
            this.customerName = customerName;
            this.customerEmail = customerEmail;
            this.lastMessage = lastMessage;
            this.lastMessageAt = lastMessageAt;
        }
    }
}
