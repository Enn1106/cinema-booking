package com.cinema.movie.api;

import com.cinema.movie.model.Cinema;
import com.cinema.movie.model.CinemaRepository;
import com.cinema.movie.model.Movie;
import com.cinema.movie.model.MovieRepository;
import com.cinema.movie.model.Showtime;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Ghép suất chiếu với tên phim, tên rạp để trả về cho client và cho Booking Service. */
@Component
public class ShowtimeViews {
    private final MovieRepository movies;
    private final CinemaRepository cinemas;

    public ShowtimeViews(MovieRepository movies, CinemaRepository cinemas) {
        this.movies = movies;
        this.cinemas = cinemas;
    }

    public List<Map<String, Object>> views(List<Showtime> list) {
        Map<Long, Movie> ms = movies.findAll().stream().collect(Collectors.toMap(m -> m.id, Function.identity()));
        Map<Long, Cinema> cs = cinemas.findAll().stream().collect(Collectors.toMap(c -> c.id, Function.identity()));
        return list.stream().map(s -> view(s, ms.get(s.movieId), cs.get(s.cinemaId))).toList();
    }

    public Map<String, Object> view(Showtime s) {
        return view(s, movies.findById(s.movieId).orElse(null), cinemas.findById(s.cinemaId).orElse(null));
    }

    private Map<String, Object> view(Showtime s, Movie m, Cinema c) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", s.id);
        v.put("movieId", s.movieId);
        v.put("movieTitle", m == null ? null : m.title);
        v.put("durationMinutes", m == null ? null : m.durationMinutes);
        v.put("cinemaId", s.cinemaId);
        v.put("cinemaName", c == null ? null : c.name);
        v.put("cinemaAddress", c == null ? null : c.address);
        v.put("room", s.room);
        v.put("format", s.format);
        v.put("startTime", s.startTime);
        v.put("price", s.price);
        v.put("seatRows", s.seatRows);
        v.put("seatCols", s.seatCols);
        v.put("status", s.status);
        v.put("available", "ACTIVE".equals(s.status) && s.startTime.isAfter(LocalDateTime.now()));
        return v;
    }
}
