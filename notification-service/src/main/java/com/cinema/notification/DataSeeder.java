package com.cinema.notification;

import com.cinema.notification.model.Notification;
import com.cinema.notification.model.Repositories.NotificationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner {
    private final NotificationRepository repo;

    @Value("${app.seed:true}")
    private boolean seed;

    public DataSeeder(NotificationRepository repo) {
        this.repo = repo;
    }

    @Override
    public void run(String... args) {
        if (!seed || repo.count() > 0) return;
        add(2L, "WELCOME", "Chào mừng đến Ci Gi Vi", "Chọn phim, chọn ghế và nhận vé điện tử chỉ trong vài bước.");
        add(1L, "SYSTEM", "Hệ thống đã sẵn sàng", "Bạn có thể thêm phim và suất chiếu ở trang Quản trị.");
    }

    private void add(Long userId, String type, String title, String content) {
        Notification n = new Notification();
        n.userId = userId;
        n.type = type;
        n.title = title;
        n.content = content;
        repo.save(n);
    }
}
