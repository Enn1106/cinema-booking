package com.cinema.booking.client;

import com.cinema.booking.common.ApiException;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/** Gọi Movie Service qua API nội bộ (không đọc thẳng database của dịch vụ khác). */
@Component
public class MovieClient {
    private final RestClient http;

    public MovieClient(@Value("${app.movie-url}") String url, @Value("${app.internal-token}") String token) {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(3000);
        f.setReadTimeout(3000);
        this.http = RestClient.builder().baseUrl(url).requestFactory(f).defaultHeader("X-Internal-Token", token).build();
    }

    /** Trả về thông tin suất chiếu. 404 nếu không tồn tại, 503 nếu Movie Service không phản hồi. */
    public Map<String, Object> showtime(Long showtimeId) {
        try {
            return http.get().uri("/internal/showtimes/{id}", showtimeId)
                    .retrieve().body(new ParameterizedTypeReference<Map<String, Object>>() {});
        } catch (HttpClientErrorException.NotFound e) {
            throw new ApiException(404, "NOT_FOUND", "Không tìm thấy suất chiếu");
        } catch (Exception e) {
            throw new ApiException(503, "SERVICE_UNAVAILABLE", "Movie Service không phản hồi, vui lòng thử lại sau");
        }
    }
}
