package com.cinema.movie;

import com.cinema.movie.config.DataDir;
import com.cinema.movie.data.MovieData;
import com.cinema.movie.data.MovieImporter;
import com.cinema.movie.model.Cinema;
import com.cinema.movie.model.CinemaRepository;
import com.cinema.movie.model.Movie;
import com.cinema.movie.model.MovieRepository;
import com.cinema.movie.model.Showtime;
import com.cinema.movie.model.ShowtimeRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/**
 * Nạp dữ liệu khi khởi động:
 * - Phim: từ data/movies.json (chung cho cả nhóm, nằm trên Git); không có thì dùng bản dự phòng trong .jar. Chỉ THÊM phim chưa có, không ghi đè.
 * - Rạp: 2 rạp Ci Gi Vi Hà Đông và Ci Gi Vi Cầu Giấy (sửa địa chỉ chi tiết ở trang Quản trị, tab Rạp chiếu).
 * - Suất chiếu: sinh tự động 5 ngày tới (giờ chiếu và giá vé là DỮ LIỆU MINH HỌA, không phải lịch thật).
 * Sau bước này, MovieSync cập nhật danh sách phim từ TMDB (cần mạng).
 */
@Component
public class DataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final LocalTime[][] SLOT_SETS = {
            {LocalTime.of(9, 30), LocalTime.of(13, 0), LocalTime.of(16, 30), LocalTime.of(20, 0)},
            {LocalTime.of(10, 30), LocalTime.of(14, 0), LocalTime.of(17, 30), LocalTime.of(21, 0)}
    };
    private static final int MOVIES_PER_CINEMA = 8;

    private final MovieRepository movies;
    private final CinemaRepository cinemas;
    private final ShowtimeRepository showtimes;
    private final MovieImporter importer;
    private final DataDir dataDir;
    private final ObjectMapper mapper;

    @Value("${app.seed:true}")
    private boolean seed;

    public DataSeeder(MovieRepository movies, CinemaRepository cinemas, ShowtimeRepository showtimes,
                      MovieImporter importer, DataDir dataDir, ObjectMapper mapper) {
        this.movies = movies;
        this.cinemas = cinemas;
        this.showtimes = showtimes;
        this.importer = importer;
        this.dataDir = dataDir;
        this.mapper = mapper;
    }

    @Override
    public void run(String... args) {
        if (!seed) return;
        List<MovieData> data = loadMovieData();
        MovieImporter.Result r = importer.upsert(data, false);
        log.info("Nhập phim từ movies.json: thêm {}, bỏ qua {} (đã có)", r.created(), r.skipped());
        if (cinemas.count() == 0) {
            // Địa chỉ ghi ở mức quận. Hãy cập nhật số nhà, tên đường ở Quản trị, tab Rạp chiếu.
            cinema("Ci Gi Vi Hà Đông", "Quận Hà Đông", "Hà Nội");
            cinema("Ci Gi Vi Cầu Giấy", "Quận Cầu Giấy", "Hà Nội");
        }
        if (showtimes.countByStartTimeAfter(LocalDateTime.now()) == 0) seedShowtimes(data);
    }

    private List<MovieData> loadMovieData() {
        TypeReference<List<MovieData>> type = new TypeReference<>() {};
        Path file = dataDir.dataDir().resolve("movies.json");
        try {
            if (Files.isRegularFile(file)) return mapper.readValue(Files.readAllBytes(file), type);
        } catch (IOException e) {
            log.warn("Không đọc được {}: {}. Dùng bản dự phòng.", file, e.getMessage());
        }
        try (InputStream in = new ClassPathResource("seed/movies.json").getInputStream()) {
            return mapper.readValue(in, type);
        } catch (IOException e) {
            log.warn("Không đọc được bản dự phòng seed/movies.json: {}", e.getMessage());
            return List.of();
        }
    }

    /** 5 ngày tới, mỗi rạp chiếu 8 phim mỗi ngày (phim đầu bảng chiếu ở cả hai rạp, các phim khác xoay vòng để phim nào cũng có suất), mỗi phim một phòng riêng nên không chồng giờ. */
    private void seedShowtimes(List<MovieData> data) {
        Map<String, List<String>> formatsByTitle = new HashMap<>();
        for (MovieData d : data) {
            if (d.title() != null && d.formats() != null && !d.formats().isEmpty()) {
                formatsByTitle.put(d.title().trim().toLowerCase(Locale.ROOT), d.formats());
            }
        }
        List<Movie> now = movies.findAll(Sort.by("id")).stream().filter(m -> "NOW_SHOWING".equals(m.status)).toList();
        List<Cinema> cs = cinemas.findAll(Sort.by("id"));
        if (now.isEmpty() || cs.isEmpty()) return;
        int others = now.size() - 1;
        List<Showtime> out = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int d = 0; d < 5; d++) {
            LocalDate day = today.plusDays(d);
            boolean weekend = day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
            for (int c = 0; c < cs.size(); c++) {
                for (int k = 0; k < MOVIES_PER_CINEMA; k++) {
                    int idx = (k == 0 || others <= 0) ? 0 : 1 + ((d * cs.size() + c) * (MOVIES_PER_CINEMA - 1) + (k - 1)) % others;
                    Movie m = now.get(idx);
                    List<String> fmts = formatsByTitle.getOrDefault(m.title.trim().toLowerCase(Locale.ROOT), List.of("2D Phụ đề Việt"));
                    LocalTime[] slots = SLOT_SETS[k % 2];
                    int n = k == 0 ? 4 : 3;
                    for (int i = 0; i < n; i++) {
                        LocalDateTime start = LocalDateTime.of(day, slots[i]);
                        if (!start.isAfter(LocalDateTime.now())) continue;
                        Showtime st = new Showtime();
                        st.movieId = m.id;
                        st.cinemaId = cs.get(c).id;
                        st.room = "Phòng " + (k + 1);
                        st.startTime = start;
                        st.format = fmts.get(i % fmts.size());
                        st.price = new BigDecimal((slots[i].getHour() < 17 ? 75000 : 95000) + (weekend ? 10000 : 0));
                        st.seatRows = 7 + k % 3;
                        st.seatCols = 12;
                        out.add(st);
                    }
                }
            }
        }
        showtimes.saveAll(out);
        log.info("Đã sinh {} suất chiếu mẫu cho 5 ngày tới", out.size());
    }

    private void cinema(String name, String address, String city) {
        Cinema c = new Cinema();
        c.name = name;
        c.address = address;
        c.city = city;
        cinemas.save(c);
    }
}
