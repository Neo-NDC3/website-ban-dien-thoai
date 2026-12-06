package com.phonestore.notification.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;
import com.phonestore.notification.dto.NotificationResponse;
import com.phonestore.notification.model.UserNotification;
import com.phonestore.notification.repository.UserNotificationRepository;

@Service
@Transactional(readOnly = true)
public class DefaultNotificationService implements NotificationService {

    private final UserNotificationRepository notificationRepository;
    private final AccountUserRepository accountUserRepository;

    public DefaultNotificationService(
            UserNotificationRepository notificationRepository,
            AccountUserRepository accountUserRepository) {
        this.notificationRepository = notificationRepository;
        this.accountUserRepository = accountUserRepository;
    }

    @Override
    public List<NotificationResponse> getNotifications(String userEmail) {
        AccountUser user = requireUser(userEmail);
        return notificationRepository.findTop30ByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public void markRead(String userEmail, Long notificationId) {
        AccountUser user = requireUser(userEmail);
        UserNotification notification = notificationRepository.findByIdAndUserId(notificationId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        if (!notification.isRead()) {
            notification.markRead();
            notificationRepository.save(notification);
        }
    }

    @Override
    @Transactional
    public void markAllRead(String userEmail) {
        AccountUser user = requireUser(userEmail);
        notificationRepository.markAllReadByUserId(user.getId());
    }

    @Override
    @Transactional
    public void clearAll(String userEmail) {
        AccountUser user = requireUser(userEmail);
        notificationRepository.deleteAllByUserId(user.getId());
    }

    @Override
    @Transactional
    public void notifyUser(AccountUser user, String title, String message, String type, String link) {
        if (user == null || user.getId() == null) {
            return;
        }
        notificationRepository.save(new UserNotification(user, title, message, type, link));
    }

    @Override
    @Transactional
    public void notifyAdmins(String title, String message, String type, String link, Long excludeUserId) {
        List<AccountUser> admins = accountUserRepository.findAllByRoleOrderByCreatedAtDesc(UserRole.ADMIN);
        for (AccountUser admin : admins) {
            if (!admin.isActive()) {
                continue;
            }
            if (excludeUserId != null && excludeUserId.equals(admin.getId())) {
                continue;
            }
            notificationRepository.save(new UserNotification(admin, title, message, type, link));
        }
    }

    private AccountUser requireUser(String userEmail) {
        return accountUserRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private NotificationResponse toResponse(UserNotification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getType(),
                notification.getLink(),
                notification.isRead(),
                notification.getCreatedAt());
    }
}
