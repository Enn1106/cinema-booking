package com.cinema.movie.api;

import com.cinema.movie.common.ApiException;
import com.cinema.movie.common.Auth;
import com.cinema.movie.model.CinemaRepository;
import com.cinema.movie.model.Movie;
import com.cinema.movie.model.MovieRepository;
import com.cinema.movie.model.Showtime;
import com.cinema.movie.model.ShowtimeRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/showtimes")
public class ShowtimeController {
    private final ShowtimeRepository showtimes;
    private final MovieRepository movies;
    private final CinemaRepository cinemas;
    private final ShowtimeViews views;

    public ShowtimeController(ShowtimeRepository showtimes, MovieRepository movies, CinemaRepository cinemas, ShowtimeViews views) {
        this.showtimes = showtimes;
        this.movies = movies;
        this.cinemas = cinemas;
        this.views = views;
    }

    public record CreateRequest(
            @NotNull Long movieId,
            @NotNull Long cinemaId,
            @NotBlank String room,
            @NotNull LocalDateTime startTime,
            @NotNull @Positive BigDecimal price,
            String format,
            Integer seatRows,
            Integer seatCols) {}

    /** Suất chiếu sắp tới còn hiệu lực, lọc theo phim, rạp, ngày. */
    @GetMapping
    public List<Map<String, Object>> list(@RequestParam(required = false) Long movieId,
                                           @RequestParam(required = false) Long cinemaId,
                                           @RequestParam(required = false) LocalDate date) {
        List<Showtime> list = showtimes.findByStatusAndStartTimeAfterOrderByStartTime("ACTIVE", LocalDateTime.now()).stream()
                .filter(s -> movieId == null || movieId.equals(s.movieId))
                .filter(s -> cinemaId == null || cinemaId.equals(s.cinemaId))
                .filter(s -> date == null || s.startTime.toLocalDate().equals(date))
                .toList();
        return views.views(list);
    }

    /** Toàn bộ suất chiếu (kể cả đã qua, đã hủy) cho trang quản trị. */
    @GetMapping("/all")
    public List<Map<String, Object>> all(HttpServletRequest req) {
        Auth.require(req, "ADMIN");
        return views.views(showtimes.findAllByOrderByStartTimeDesc());
    }

    @GetMapping("/{id}")
    public Map<String, Object> get(@PathVariable Long id) {
        return views.view(find(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> create(HttpServletRequest req, @Valid @RequestBody CreateRequest r) {
        Auth.require(req, "ADMIN");
        Movie movie = movies.findById(r.movieId()).orElseThrow(() -> new ApiException(404, "NOT_FOUND", "Không tìm thấy phim"));
        if (!cinemas.existsById(r.cinemaId())) throw new ApiException(404, "NOT_FOUND", "Không tìm thấy rạp");
        if (!r.startTime().isAfter(LocalDateTime.now())) {
            throw new ApiException(400, "VALIDATION_ERROR", "Giờ chiếu phải ở tương lai");
        }
        int rows = r.seatRows() == null ? 6 : r.seatRows();
        int cols = r.seatCols() == null ? 10 : r.seatCols();
        if (rows < 1 || rows > 26 || cols < 1 || cols > 30) {
            throw new ApiException(400, "VALIDATION_ERROR", "Sơ đồ ghế tối đa 26 hàng x 30 cột");
        }
        // Không cho hai suất chồng giờ trong cùng một phòng (thời lượng phim + 15 phút dọn phòng).
        long gap = (movie.durationMinutes == null ? 120 : movie.durationMinutes) + 15L;
        for (Showtime o : showtimes.findByCinemaIdAndRoomAndStatus(r.cinemaId(), r.room().trim(), "ACTIVE")) {
            if (Math.abs(Duration.between(o.startTime, r.startTime()).toMinutes()) < gap) {
                throw new ApiException(409, "SHOWTIME_CONFLICT", "Phòng này đã có suất chiếu gần giờ đó");
            }
        }
        Showtime s = new Showtime();
        s.movieId = r.movieId();
        s.cinemaId = r.cinemaId();
        s.room = r.room().trim();
        s.startTime = r.startTime();
        s.price = r.price();
        if (r.format() != null && !r.format().isBlank()) s.format = r.format().trim();
        s.seatRows = rows;
        s.seatCols = cols;
        return views.view(showtimes.save(s));
    }

    @PatchMapping("/{id}/cancel")
    public Map<String, Object> cancel(HttpServletRequest req, @PathVariable Long id) {
        Auth.require(req, "ADMIN");
        Showtime s = find(id);
        if ("CANCELLED".equals(s.status)) throw new ApiException(409, "INVALID_STATE", "Suất chiếu đã bị hủy");
        s.status = "CANCELLED";
        return views.view(showtimes.save(s));
    }

    private Showtime find(Long id) {
        return showtimes.findById(id).orElseThrow(() -> new ApiException(404, "NOT_FOUND", "Không tìm thấy suất chiếu"));
    }
}
