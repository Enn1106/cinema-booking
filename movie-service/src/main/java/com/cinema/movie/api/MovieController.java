package com.cinema.movie.api;

import com.cinema.movie.common.ApiException;
import com.cinema.movie.common.Auth;
import com.cinema.movie.model.Movie;
import com.cinema.movie.model.MovieRepository;
import com.cinema.movie.model.ShowtimeRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/movies")
public class MovieController {
    private static final Set<String> STATUSES = Set.of("NOW_SHOWING", "COMING_SOON", "ENDED");

    private final MovieRepository movies;
    private final ShowtimeRepository showtimes;

    public MovieController(MovieRepository movies, ShowtimeRepository showtimes) {
        this.movies = movies;
        this.showtimes = showtimes;
    }

    public record MovieRequest(
            @NotBlank String title,
            String description,
            String genre,
            @NotNull @Min(value = 1, message = "Thời lượng phải lớn hơn 0") Integer durationMinutes,
            Double rating,
            String ageRating,
            String posterUrl,
            String trailerUrl,
            String status) {}

    /** Tìm theo tên (không phân biệt hoa thường và dấu), lọc theo trạng thái và thể loại. */
    @GetMapping
    public List<Movie> list(@RequestParam(required = false) String status,
                            @RequestParam(required = false) String q,
                            @RequestParam(required = false) String genre) {
        String key = q == null ? "" : fold(q);
        return movies.findAll(Sort.by(Sort.Direction.DESC, "id")).stream()
                .filter(m -> status == null || status.isBlank() || status.equals(m.status))
                .filter(m -> genre == null || genre.isBlank() || (m.genre != null && List.of(m.genre.toLowerCase(Locale.ROOT).split(", ")).contains(genre.trim().toLowerCase(Locale.ROOT))))
                .filter(m -> key.isEmpty() || fold(m.title).contains(key))
                .toList();
    }

    @GetMapping("/{id}")
    public Movie get(@PathVariable Long id) {
        return movies.findById(id).orElseThrow(() -> new ApiException(404, "NOT_FOUND", "Không tìm thấy phim"));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Movie create(HttpServletRequest req, @Valid @RequestBody MovieRequest r) {
        Auth.require(req, "ADMIN");
        return movies.save(apply(new Movie(), r));
    }

    @PutMapping("/{id}")
    public Movie update(HttpServletRequest req, @PathVariable Long id, @Valid @RequestBody MovieRequest r) {
        Auth.require(req, "ADMIN");
        return movies.save(apply(get(id), r));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(HttpServletRequest req, @PathVariable Long id) {
        Auth.require(req, "ADMIN");
        Movie m = get(id);
        if (showtimes.existsByMovieId(id)) {
            throw new ApiException(409, "HAS_SHOWTIMES", "Phim đã có suất chiếu, hãy chuyển sang trạng thái ENDED thay vì xóa");
        }
        movies.delete(m);
    }

    private Movie apply(Movie m, MovieRequest r) {
        if (r.status() != null && !STATUSES.contains(r.status())) {
            throw new ApiException(400, "VALIDATION_ERROR", "Trạng thái phải là NOW_SHOWING, COMING_SOON hoặc ENDED");
        }
        m.title = r.title().trim();
        m.description = r.description();
        m.genre = r.genre();
        m.durationMinutes = r.durationMinutes();
        m.rating = r.rating();
        m.ageRating = r.ageRating();
        m.posterUrl = cleanUrl(r.posterUrl());
        m.trailerUrl = cleanUrl(r.trailerUrl());
        if (r.status() != null) m.status = r.status();
        return m;
    }

    /** Chỉ nhận link http(s) hoặc ảnh đã tải lên (/api/posters/...). */
    private static String cleanUrl(String u) {
        if (u == null || u.isBlank()) return null;
        String t = u.trim();
        if (t.startsWith("http://") || t.startsWith("https://") || t.startsWith("/api/posters/")) return t;
        throw new ApiException(400, "VALIDATION_ERROR", "Link phải bắt đầu bằng http://, https:// hoặc /api/posters/");
    }

    private static String fold(String s) {
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'D');
        return n.toLowerCase(Locale.ROOT).trim();
    }
}
