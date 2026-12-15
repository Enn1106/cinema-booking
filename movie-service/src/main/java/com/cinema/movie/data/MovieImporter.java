package com.cinema.movie.data;

import com.cinema.movie.common.ApiException;
import com.cinema.movie.model.Movie;
import com.cinema.movie.model.MovieRepository;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Nhập và xuất danh sách phim theo định dạng data/movies.json (khóa nhận diện phim là tên phim). */
@Service
public class MovieImporter {
    public static final String POSTER_PREFIX = "/api/posters/";
    private static final Set<String> STATUSES = Set.of("NOW_SHOWING", "COMING_SOON", "ENDED");

    public record Result(int created, int updated, int skipped) {}

    private final MovieRepository movies;

    public MovieImporter(MovieRepository movies) {
        this.movies = movies;
    }

    /** overwrite=false: chỉ thêm phim chưa có (an toàn khi khởi động). overwrite=true: ghi đè cả phim đã có cùng tên. */
    @Transactional
    public Result upsert(List<MovieData> list, boolean overwrite) {
        Map<String, Movie> byTitle = new HashMap<>();
        Map<String, Movie> bySource = new HashMap<>();
        for (Movie m : movies.findAll()) {
            byTitle.putIfAbsent(key(m.title), m);
            if (m.sourceUrl != null) bySource.put(m.sourceUrl, m);
        }
        int created = 0, updated = 0, skipped = 0;
        for (MovieData d : list) {
            if (d == null || d.title() == null || d.title().isBlank()) {
                skipped++;
                continue;
            }
            Movie m = d.sourceUrl() == null ? null : bySource.get(d.sourceUrl());
            if (m == null) {
                m = byTitle.get(key(d.title()));
                // Trùng tên nhưng khác trang nguồn là hai phim khác nhau (ví dụ bản cũ và bản làm lại).
                if (m != null && m.sourceUrl != null && d.sourceUrl() != null) m = null;
            }
            boolean isNew = m == null;
            if (!isNew && !overwrite) {
                skipped++;
                continue;
            }
            if (isNew) m = new Movie();
            apply(m, d);
            movies.save(m);
            byTitle.put(key(m.title), m);
            if (isNew) created++;
            else updated++;
        }
        return new Result(created, updated, skipped);
    }

    void apply(Movie m, MovieData d) {
        m.title = d.title().trim();
        m.genre = d.genre();
        m.durationMinutes = d.durationMinutes() != null && d.durationMinutes() > 0 ? d.durationMinutes() : null;
        m.rating = d.rating() == null ? 0.0 : d.rating();
        m.ageRating = d.ageRating() == null || d.ageRating().isBlank() ? null : d.ageRating().trim();
        m.status = d.status() != null && STATUSES.contains(d.status()) ? d.status() : "NOW_SHOWING";
        m.description = d.description() != null && d.description().length() > 2000 ? d.description().substring(0, 2000) : d.description();
        m.posterUrl = posterToUrl(d.poster());
        m.trailerUrl = d.trailerUrl() == null || d.trailerUrl().isBlank() ? null : d.trailerUrl().trim();
        if (d.sourceUrl() != null) m.sourceUrl = d.sourceUrl();
    }

    public List<MovieData> exportAll() {
        return movies.findAll(Sort.by("id")).stream().map(m -> new MovieData(
                m.title, m.genre, m.durationMinutes, m.rating, m.ageRating, m.status, m.description,
                urlToPoster(m.posterUrl), m.trailerUrl, null, m.sourceUrl)).toList();
    }

    /** "abc.jpg" thành /api/posters/abc.jpg; link http(s) giữ nguyên; tên tệp luôn bị cắt bỏ phần đường dẫn. */
    static String posterToUrl(String poster) {
        if (poster == null || poster.isBlank()) return null;
        String p = poster.trim();
        if (p.startsWith("http://") || p.startsWith("https://")) return p;
        if (p.startsWith(POSTER_PREFIX)) p = p.substring(POSTER_PREFIX.length());
        String name = Paths.get(p.replace('\\', '/')).getFileName().toString();
        if (name.isBlank() || name.startsWith(".")) throw new ApiException(400, "VALIDATION_ERROR", "Tên tệp poster không hợp lệ: " + poster);
        return POSTER_PREFIX + name;
    }

    static String urlToPoster(String url) {
        if (url == null) return null;
        return url.startsWith(POSTER_PREFIX) ? url.substring(POSTER_PREFIX.length()) : url;
    }

    private static String key(String title) {
        return title == null ? "" : title.trim().toLowerCase(Locale.ROOT);
    }
}
