package com.phonestore.notification.service;

import java.util.List;

import com.phonestore.auth.model.AccountUser;
import com.phonestore.notification.dto.NotificationResponse;

public interface NotificationService {

    List<NotificationResponse> getNotifications(String userEmail);

    void markRead(String userEmail, Long notificationId);

    void markAllRead(String userEmail);

    void clearAll(String userEmail);

    void notifyUser(AccountUser user, String title, String message, String type, String link);

    void notifyAdmins(String title, String message, String type, String link, Long excludeUserId);
}
