package com.ats.notifications;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findTop20ByUserIdOrderByIdDesc(Long userId);
    List<Notification> findTop30ByUserIdIsNullOrderByIdDesc();
    List<Notification> findByUserIdAndReadAtIsNull(Long userId);
    List<Notification> findByUserIdIsNullAndReadAtIsNull();
}
