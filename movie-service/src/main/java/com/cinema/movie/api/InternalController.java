package com.cinema.movie.api;

import com.cinema.movie.common.ApiException;
import com.cinema.movie.model.ShowtimeRepository;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** API nội bộ cho Booking Service (cần header X-Internal-Token, Gateway không định tuyến ra ngoài). */
@RestController
public class InternalController {
    private final ShowtimeRepository showtimes;
    private final ShowtimeViews views;

    public InternalController(ShowtimeRepository showtimes, ShowtimeViews views) {
        this.showtimes = showtimes;
        this.views = views;
    }

    /** Trả về thông tin suất chiếu và cờ available (còn hiệu lực và chưa bắt đầu). */
    @GetMapping("/internal/showtimes/{id}")
    public Map<String, Object> showtime(@PathVariable Long id) {
        return views.view(showtimes.findById(id).orElseThrow(() -> new ApiException(404, "NOT_FOUND", "Không tìm thấy suất chiếu")));
    }
}
