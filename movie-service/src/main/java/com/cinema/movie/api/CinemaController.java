package com.cinema.movie.api;

import com.cinema.movie.common.ApiException;
import com.cinema.movie.common.Auth;
import com.cinema.movie.model.Cinema;
import com.cinema.movie.model.CinemaRepository;
import com.cinema.movie.model.ShowtimeRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cinemas")
public class CinemaController {
    private final CinemaRepository cinemas;
    private final ShowtimeRepository showtimes;

    public CinemaController(CinemaRepository cinemas, ShowtimeRepository showtimes) {
        this.cinemas = cinemas;
        this.showtimes = showtimes;
    }

    public record CinemaRequest(@NotBlank String name, String address, String city) {}

    @GetMapping
    public List<Cinema> list() {
        return cinemas.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Cinema create(HttpServletRequest req, @Valid @RequestBody CinemaRequest r) {
        Auth.require(req, "ADMIN");
        Cinema c = new Cinema();
        c.name = r.name().trim();
        c.address = r.address();
        c.city = r.city();
        return cinemas.save(c);
    }

    @PutMapping("/{id}")
    public Cinema update(HttpServletRequest req, @PathVariable Long id, @Valid @RequestBody CinemaRequest r) {
        Auth.require(req, "ADMIN");
        Cinema c = cinemas.findById(id).orElseThrow(() -> new ApiException(404, "NOT_FOUND", "Không tìm thấy rạp"));
        c.name = r.name().trim();
        c.address = r.address();
        c.city = r.city();
        return cinemas.save(c);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(HttpServletRequest req, @PathVariable Long id) {
        Auth.require(req, "ADMIN");
        if (!cinemas.existsById(id)) throw new ApiException(404, "NOT_FOUND", "Không tìm thấy rạp");
        if (showtimes.existsByCinemaId(id)) throw new ApiException(409, "HAS_SHOWTIMES", "Rạp đã có suất chiếu, không thể xóa");
        cinemas.deleteById(id);
    }
}
