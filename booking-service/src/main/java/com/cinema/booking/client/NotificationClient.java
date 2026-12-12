package com.cinema.booking.client;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Notification lỗi chỉ ghi log: đơn đặt vé vẫn được tạo (kết nối lỏng giữa các dịch vụ). */
@Component
public class NotificationClient {
    private static final Logger log = LoggerFactory.getLogger(NotificationClient.class);
    private final RestClient http;

    public NotificationClient(@Value("${app.notification-url}") String url, @Value("${app.internal-token}") String token) {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(3000);
        f.setReadTimeout(3000);
        this.http = RestClient.builder().baseUrl(url).requestFactory(f).defaultHeader("X-Internal-Token", token).build();
    }

    public void send(Long userId, String type, String title, String content) {
        try {
            http.post().uri("/internal/notifications")
                    .body(Map.of("userId", userId, "type", type, "title", title, "content", content))
                    .retrieve().toBodilessEntity();
        } catch (Exception e) {
            log.warn("Không gửi được thông báo cho user {}: {}", userId, e.getMessage());
        }
    }
}
