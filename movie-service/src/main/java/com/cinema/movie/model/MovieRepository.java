package com.cinema.movie.model;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MovieRepository extends JpaRepository<Movie, Long> {
    Optional<Movie> findFirstBySourceUrl(String sourceUrl);

    List<Movie> findBySourceUrlIsNotNullAndStatusNot(String status);
}
