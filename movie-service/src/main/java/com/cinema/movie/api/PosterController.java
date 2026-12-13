package com.cinema.movie.api;

import com.cinema.movie.common.ApiException;
import com.cinema.movie.common.Auth;
import com.cinema.movie.config.DataDir;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Tải poster lên (ADMIN). Ảnh lưu vào data/posters/ nên commit được lên Git cho cả nhóm. */
@RestController
public class PosterController {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private final DataDir dir;

    public PosterController(DataDir dir) {
        this.dir = dir;
    }

    @PostMapping(value = "/api/movies/poster", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> upload(HttpServletRequest req, @RequestParam("file") MultipartFile file) throws IOException {
        Auth.require(req, "ADMIN");
        if (file.isEmpty()) throw new ApiException(400, "VALIDATION_ERROR", "Chưa chọn tệp ảnh");
        if (file.getSize() > MAX_BYTES) throw new ApiException(400, "VALIDATION_ERROR", "Ảnh tối đa 5 MB");
        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(12);
        }
        String ext = detect(head);
        if (ext == null) throw new ApiException(400, "VALIDATION_ERROR", "Chỉ nhận ảnh JPG, PNG hoặc WEBP");
        String name = UUID.randomUUID().toString().replace("-", "").substring(0, 16) + ext;
        Path target = dir.posterDir().resolve(name);
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return Map.of("url", "/api/posters/" + name, "file", name);
    }

    /** Kiểm tra theo nội dung tệp (không tin tên tệp hay Content-Type do client gửi). */
    private static String detect(byte[] h) {
        if (h.length >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) return ".jpg";
        if (h.length >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G') return ".png";
        if (h.length >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') return ".webp";
        return null;
    }
}
