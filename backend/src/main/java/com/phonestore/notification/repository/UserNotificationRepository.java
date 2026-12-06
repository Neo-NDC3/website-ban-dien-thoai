package com.phonestore.notification.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.phonestore.notification.model.UserNotification;

public interface UserNotificationRepository extends JpaRepository<UserNotification, Long> {

    List<UserNotification> findTop30ByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<UserNotification> findByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("update UserNotification n set n.read = true where n.user.id = :userId and n.read = false")
    void markAllReadByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("delete from UserNotification n where n.user.id = :userId")
    void deleteAllByUserId(@Param("userId") Long userId);
}
