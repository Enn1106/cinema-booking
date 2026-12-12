package com.cinema.notification.api;

import com.cinema.notification.common.ApiException;
import com.cinema.notification.common.Auth;
import com.cinema.notification.model.DeliveryLog;
import com.cinema.notification.model.Notification;
import com.cinema.notification.model.Repositories.DeliveryLogRepository;
import com.cinema.notification.model.Repositories.NotificationRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class NotificationController {
    private static final Logger log = LoggerFactory.getLogger(NotificationController.class);
    private final NotificationRepository repo;
    private final DeliveryLogRepository logs;

    public NotificationController(NotificationRepository repo, DeliveryLogRepository logs) {
        this.repo = repo;
        this.logs = logs;
    }

    public record SendRequest(@NotNull Long userId, String type, @NotBlank String title, String content) {}

    /** Dịch vụ khác (Booking) gọi để gửi thông báo. */
    @PostMapping("/internal/notifications")
    @ResponseStatus(HttpStatus.CREATED)
    public Notification send(@Valid @RequestBody SendRequest r) {
        Notification n = new Notification();
        n.userId = r.userId();
        n.type = r.type();
        n.title = r.title();
        n.content = r.content();
        repo.save(n);
        record(n, "IN_APP", "OK");
        // Email giả lập: chỉ ghi log, không gửi thật.
        log.info("[EMAIL-MOCK] gửi tới user {}: {}", n.userId, n.title);
        record(n, "EMAIL", "MOCK_SENT");
        return n;
    }

    private void record(Notification n, String channel, String result) {
        DeliveryLog d = new DeliveryLog();
        d.notificationId = n.id;
        d.channel = channel;
        d.result = result;
        logs.save(d);
    }

    @GetMapping("/api/notifications")
    public List<Notification> mine(HttpServletRequest req) {
        return repo.findTop50ByUserIdOrderByCreatedAtDesc(Auth.require(req).id());
    }

    @GetMapping("/api/notifications/unread-count")
    public Map<String, Long> unread(HttpServletRequest req) {
        return Map.of("count", repo.countByUserIdAndReadFalse(Auth.require(req).id()));
    }

    @PatchMapping("/api/notifications/{id}/read")
    public Notification read(HttpServletRequest req, @PathVariable Long id) {
        Auth.User u = Auth.require(req);
        Notification n = repo.findById(id).orElseThrow(() -> new ApiException(404, "NOT_FOUND", "Không tìm thấy thông báo"));
        if (!n.userId.equals(u.id())) throw new ApiException(403, "FORBIDDEN", "Không phải thông báo của bạn");
        n.read = true;
        return repo.save(n);
    }

    @PatchMapping("/api/notifications/read-all")
    public Map<String, Integer> readAll(HttpServletRequest req) {
        List<Notification> list = repo.findByUserIdAndReadFalse(Auth.require(req).id());
        list.forEach(n -> n.read = true);
        repo.saveAll(list);
        return Map.of("updated", list.size());
    }
}
