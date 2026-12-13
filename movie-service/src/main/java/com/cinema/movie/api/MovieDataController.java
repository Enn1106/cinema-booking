package com.cinema.movie.api;

import com.cinema.movie.common.ApiException;
import com.cinema.movie.common.Auth;
import com.cinema.movie.data.MovieData;
import com.cinema.movie.data.MovieImporter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Xuất/nhập danh sách phim (data/movies.json) để cả nhóm dùng chung dữ liệu qua Git. */
@RestController
@RequestMapping("/api/movies")
public class MovieDataController {
    private final MovieImporter importer;

    public MovieDataController(MovieImporter importer) {
        this.importer = importer;
    }

    /** Tải về toàn bộ phim hiện có, định dạng giống data/movies.json. */
    @GetMapping("/export")
    public List<MovieData> export(HttpServletRequest req) {
        Auth.require(req, "ADMIN");
        return importer.exportAll();
    }

    /** Nhập từ movies.json: phim trùng tên sẽ được ghi đè, phim mới được thêm. */
    @PostMapping("/import")
    public Map<String, Object> importJson(HttpServletRequest req, @RequestBody List<MovieData> list) {
        Auth.require(req, "ADMIN");
        if (list == null || list.isEmpty()) throw new ApiException(400, "VALIDATION_ERROR", "Tệp JSON không có phim nào");
        MovieImporter.Result r = importer.upsert(list, true);
        return Map.of("created", r.created(), "updated", r.updated(), "skipped", r.skipped());
    }
}
