package com.cinema.movie.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Thư mục data/ của repo: data/movies.json (danh sách phim) và data/posters/ (ảnh poster).
 * Nhóm commit thư mục này lên Git để mọi thành viên có cùng dữ liệu phim và poster.
 * Thứ tự tìm: biến môi trường DATA_DIR, rồi data/ ở thư mục hiện tại hoặc các thư mục cha (tối đa 4 cấp), cuối cùng tự tạo ./data.
 */
@Component
public class DataDir {
    private static final Logger log = LoggerFactory.getLogger(DataDir.class);
    private final Path dataDir;
    private final Path posterDir;

    public DataDir(@Value("${app.data-dir:}") String configured) {
        Path d = null;
        if (configured != null && !configured.isBlank()) {
            d = Paths.get(configured).toAbsolutePath().normalize();
        } else {
            Path cur = Paths.get("").toAbsolutePath();
            for (int i = 0; i < 4 && cur != null; i++, cur = cur.getParent()) {
                Path c = cur.resolve("data");
                if (Files.isDirectory(c) && (Files.exists(c.resolve("movies.json")) || Files.isDirectory(c.resolve("posters")))) {
                    d = c;
                    break;
                }
            }
            if (d == null) d = Paths.get("").toAbsolutePath().resolve("data");
        }
        this.dataDir = d;
        this.posterDir = d.resolve("posters");
        try {
            Files.createDirectories(posterDir);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        log.info("Thư mục dữ liệu phim và poster: {}", dataDir);
    }

    public Path dataDir() {
        return dataDir;
    }

    public Path posterDir() {
        return posterDir;
    }
}
