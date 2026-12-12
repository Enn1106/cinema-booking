package com.cinema.notification.model;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public class Repositories {
    private Repositories() {}

    public interface NotificationRepository extends JpaRepository<Notification, Long> {
        List<Notification> findTop50ByUserIdOrderByCreatedAtDesc(Long userId);

        long countByUserIdAndReadFalse(Long userId);

        List<Notification> findByUserIdAndReadFalse(Long userId);
    }

    public interface DeliveryLogRepository extends JpaRepository<DeliveryLog, Long> {}
}
