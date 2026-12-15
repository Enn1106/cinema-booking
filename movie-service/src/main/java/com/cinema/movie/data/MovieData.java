package com.cinema.movie.data;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * Một phim trong data/movies.json. "poster" là tên tệp trong data/posters/ hoặc link http(s).
 * "sourceUrl" là trang TMDB của phim, chỉ có ở phim do MovieSync lấy về (phim nhập tay để trống).
 * "formats" (tùy chọn) chỉ dùng khi sinh suất chiếu mẫu, ví dụ ["2D Phụ đề Việt", "2D Lồng tiếng"].
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MovieData(
        String title,
        String genre,
        Integer durationMinutes,
        Double rating,
        String ageRating,
        String status,
        String description,
        String poster,
        String trailerUrl,
        List<String> formats,
        String sourceUrl) {}
