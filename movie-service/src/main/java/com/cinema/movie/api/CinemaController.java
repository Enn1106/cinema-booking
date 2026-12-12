package com.cinema.movie.api;

import com.cinema.movie.common.Auth;
import com.cinema.movie.model.Cinema;
import com.cinema.movie.model.CinemaRepository;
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

    public CinemaController(CinemaRepository cinemas) {
        this.cinemas = cinemas;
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
}
