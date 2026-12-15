package com.cinema.movie.data;

import com.cinema.movie.config.DataDir;
import com.cinema.movie.model.Movie;
import com.cinema.movie.model.MovieRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Đồng bộ phim đang chiếu và sắp chiếu ở Việt Nam từ TMDB mỗi khi movie-service khởi động.
 * Chạy ngầm nên web dùng được ngay với phim đã có. Mất mạng thì cảnh báo và tự thử lại đến khi xong.
 * Chỉ sửa phim có sourceUrl (do đồng bộ tạo ra); phim thêm tay không bị đụng tới.
 */
@Component
public class MovieSync {
    private static final Logger log = LoggerFactory.getLogger(MovieSync.class);
    private static final String API = "https://api.themoviedb.org/3";
    private static final String IMAGES = "https://image.tmdb.org/t/p/w500";
    private static final String SOURCE = "https://www.themoviedb.org/movie/";
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int NOW_DAYS = 60;
    private static final int SOON_DAYS = 365;
    private static final int MIN_MINUTES = 60;
    private static final int MAX_PAGES = 10;
    private static final Duration FRESH = Duration.ofHours(24);
    private static final long REQUEST_DELAY_MS = 100;
    private static final long RETRY_DELAY_MS = 30_000;

    /** TMDB từ chối (token sai, bị khóa...): thử lại cũng vô ích, khác với IOException (mất mạng, TMDB quá tải). */
    static class RejectedException extends Exception {
        RejectedException(String message) {
            super(message);
        }
    }

    private final MovieRepository movies;
    private final MovieImporter importer;
    private final DataDir dir;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @Value("${app.movie-sync:true}")
    private boolean enabled;

    @Value("${app.tmdb-token:}")
    private String token;

    public MovieSync(MovieRepository movies, MovieImporter importer, DataDir dir, ObjectMapper mapper) {
        this.movies = movies;
        this.importer = importer;
        this.dir = dir;
        this.mapper = mapper;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        if (!enabled) return;
        if (token.isBlank()) token = tokenFromEnvFile(dir.dataDir().resolveSibling(".env"));
        if (token.isBlank()) {
            banner("CHƯA CÓ TMDB_TOKEN: không tự cập nhật phim, web dùng phim trong data/movies.json.",
                    "Muốn cập nhật: thêm dòng TMDB_TOKEN=... vào file .env ở thư mục gốc (xem README mục 2).");
            return;
        }
        Thread t = new Thread(this::runUntilDone, "movie-sync");
        t.setDaemon(true);
        t.start();
    }

    private void runUntilDone() {
        banner("CẦN BẬT MẠNG: đang đồng bộ phim từ TMDB.",
                "Giữ mạng và đừng tắt movie-service đến khi có thông báo HOÀN TẤT.");
        while (true) {
            try {
                String result = sync();
                banner("HOÀN TẤT đồng bộ phim. Có thể tắt mạng.", result);
                return;
            } catch (IOException e) {
                banner("MẤT MẠNG hoặc TMDB không phản hồi: đồng bộ phim CHƯA XONG.",
                        "Hãy bật mạng, hệ thống tự thử lại sau 30 giây. Web vẫn chạy với phim đã có. Chi tiết: " + e);
                try {
                    Thread.sleep(RETRY_DELAY_MS);
                } catch (InterruptedException ie) {
                    return;
                }
            } catch (Exception e) {
                banner("ĐỒNG BỘ PHIM DỪNG, giữ nguyên dữ liệu đang có.", "Lý do: " + e.getMessage());
                if (!(e instanceof RejectedException)) log.error("Chi tiết lỗi đồng bộ phim", e);
                return;
            }
        }
    }

    private String sync() throws IOException, RejectedException, InterruptedException {
        LocalDate today = LocalDate.now(VN);
        LocalDate from = today.minusDays(NOW_DAYS), tomorrow = today.plusDays(1), to = today.plusDays(SOON_DAYS);
        // Sắp chiếu trước, đang chiếu sau: phim có ở cả hai (chiếu sớm, chiếu lại) được tính là đang chiếu.
        Map<Long, String> statusById = new LinkedHashMap<>();
        discover(statusById, "COMING_SOON", tomorrow, to);
        int soon = statusById.size();
        discover(statusById, "NOW_SHOWING", from, today);
        // Danh sách rỗng là bất thường. Dừng lại, nếu không mọi phim sẽ bị chuyển sang ENDED.
        if (soon == 0 || !statusById.containsValue("NOW_SHOWING")) throw new RejectedException("TMDB trả về danh sách phim rỗng");

        int done = 0, saved = 0;
        // Đang chiếu trước, để khi trùng tên thì giữ bản đang chiếu.
        List<Map.Entry<Long, String>> order = new ArrayList<>(statusById.entrySet());
        order.sort(Comparator.comparing(e -> !"NOW_SHOWING".equals(e.getValue())));
        for (Map.Entry<Long, String> e : order) {
            if (syncOne(e.getKey(), e.getValue())) saved++;
            if (++done % 10 == 0) log.info("Đồng bộ phim: {}/{}", done, statusById.size());
        }
        int ended = 0;
        for (Movie m : movies.findBySourceUrlIsNotNullAndStatusNot("ENDED")) {
            if (statusById.keySet().stream().noneMatch(id -> m.sourceUrl.equals(SOURCE + id))) {
                m.status = "ENDED";
                movies.save(m);
                ended++;
            }
        }
        return "Đã duyệt " + statusById.size() + " phim trên TMDB, vừa cập nhật " + saved + ", hết chiếu " + ended + ".";
    }

    /** Phim có ngày chiếu rạp ở Việt Nam trong khoảng, cộng phim Việt (TMDB hay thiếu ngày chiếu VN của phim Việt). */
    private void discover(Map<Long, String> out, String status, LocalDate from, LocalDate to)
            throws IOException, RejectedException, InterruptedException {
        // include_video: TMDB đôi khi gắn nhầm phim rạp Việt là "video"; phim ngắn được lọc theo thời lượng ở syncOne.
        String base = "/discover/movie?language=vi-VN&include_adult=false&include_video=true&sort_by=popularity.desc";
        collect(out, status, base + "&region=VN&with_release_type=2%7C3&release_date.gte=" + from + "&release_date.lte=" + to);
        collect(out, status, base + "&with_original_language=vi&primary_release_date.gte=" + from + "&primary_release_date.lte=" + to);
        if ("NOW_SHOWING".equals(status)) collect(out, status, "/movie/now_playing?language=vi-VN&region=VN");
    }

    private void collect(Map<Long, String> out, String status, String path) throws IOException, RejectedException, InterruptedException {
        int pages = 1;
        for (int p = 1; p <= Math.min(pages, MAX_PAGES); p++) {
            JsonNode r = getJson(path + "&page=" + p);
            if (r == null) return;
            pages = r.path("total_pages").asInt(1);
            r.path("results").forEach(m -> out.put(m.path("id").asLong(), status));
        }
    }

    private boolean syncOne(long id, String status) throws IOException, RejectedException, InterruptedException {
        Movie m = movies.findFirstBySourceUrl(SOURCE + id).orElse(null);
        if (m != null && m.syncedAt != null && m.syncedAt.isAfter(Instant.now().minus(FRESH))) {
            if (!status.equals(m.status)) {
                m.status = status;
                movies.save(m);
            }
            return false;
        }
        JsonNode n = getJson("/movie/" + id + "?language=vi-VN&append_to_response=release_dates,videos,translations&include_video_language=vi,en");
        if (n == null || text(n, "title") == null) return false;
        if (m == null) {
            int runtime = n.path("runtime").asInt(0);
            if (runtime > 0 && runtime < MIN_MINUTES) return false; // phim ngắn, không chiếu rạp
            // Trùng tên: phim nhập tay, hoặc TMDB có hai mục cho cùng một phim. Giữ phim đã có.
            String title = text(n, "title");
            if (movies.findAll().stream().anyMatch(x -> title.equalsIgnoreCase(x.title) && !"ENDED".equals(x.status))) {
                log.info("Bỏ qua \"{}\" ({}): đã có phim cùng tên", title, id);
                return false;
            }
            m = new Movie();
        }
        String poster = downloadPoster(text(n, "poster_path"), id);
        if (poster == null) poster = MovieImporter.urlToPoster(m.posterUrl); // giữ poster cũ nếu lần này không tải được
        importer.apply(m, toData(n, status, poster));
        m.syncedAt = Instant.now();
        movies.save(m);
        return true;
    }

    /** Tải poster vào data/posters/ để web không cần mạng. Trả về tên tệp, hoặc null nếu phim không có ảnh hợp lệ. */
    private String downloadPoster(String path, long id) throws IOException, RejectedException, InterruptedException {
        if (path == null) return null;
        String name = "tmdb-" + id + ".jpg";
        Path target = dir.posterDir().resolve(name);
        if (Files.exists(target)) return name;
        byte[] img = fetch(IMAGES + path, false);
        if (img == null || img.length < 3 || (img[0] & 0xFF) != 0xFF || (img[1] & 0xFF) != 0xD8) {
            log.warn("Không tải được poster của phim {}", id);
            return null;
        }
        // Ghi qua tệp tạm để mất điện hay tắt giữa chừng không để lại ảnh hỏng.
        Path tmp = dir.posterDir().resolve(name + ".tmp");
        Files.write(tmp, img);
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        return name;
    }

    private JsonNode getJson(String path) throws IOException, RejectedException, InterruptedException {
        byte[] body = fetch(API + path, true);
        return body == null ? null : mapper.readTree(body);
    }

    /** Trả về null nếu 404. Token chỉ gửi tới API, không gửi tới máy chủ ảnh. */
    private byte[] fetch(String url, boolean auth) throws IOException, RejectedException, InterruptedException {
        Thread.sleep(REQUEST_DELAY_MS);
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).header("User-Agent", "movie-sync/1.0");
        if (auth) b.header("Authorization", "Bearer " + token).header("Accept", "application/json");
        HttpResponse<byte[]> res = http.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
        int code = res.statusCode();
        if (code == 200) return res.body();
        if (code == 404) return null;
        if (code == 429 || code >= 500) throw new IOException("TMDB trả về HTTP " + code);
        throw new RejectedException(code == 401 ? "TMDB_TOKEN không hợp lệ (HTTP 401), hãy kiểm tra lại file .env" : "TMDB từ chối (HTTP " + code + ")");
    }

    // ------------------------------------------------------------------ chuyển dữ liệu

    /** Đọc riêng TMDB_TOKEN từ .env, vì IntelliJ và mvn không tự nạp tệp này (Docker Compose thì có). */
    static String tokenFromEnvFile(Path env) {
        try {
            if (!Files.isRegularFile(env)) return "";
            return Files.readAllLines(env).stream().map(l -> l.replace("\uFEFF", "").trim()).filter(l -> l.startsWith("TMDB_TOKEN="))
                    .map(l -> l.substring("TMDB_TOKEN=".length()).trim().replaceAll("^[\"']|[\"']$", "")).findFirst().orElse("");
        } catch (IOException e) {
            log.warn("Không đọc được {}: {}", env, e.getMessage());
            return "";
        }
    }

    /** Thông tin TMDB không có (thời lượng, độ tuổi...) thì để trống, không điền số giả. */
    static MovieData toData(JsonNode n, String status, String poster) {
        int runtime = n.path("runtime").asInt(0);
        String genre = String.join(", ", stream(n.path("genres")).map(g -> g.path("name").asText().replaceFirst("^Phim ", "")).toList());
        String overview = text(n, "overview");
        if (overview == null) {
            overview = stream(n.path("translations").path("translations")).filter(t -> "en".equals(t.path("iso_639_1").asText()))
                    .map(t -> text(t.path("data"), "overview")).filter(o -> o != null).findFirst().orElse(null);
        }
        String age = stream(n.path("release_dates").path("results")).filter(r -> "VN".equals(r.path("iso_3166_1").asText()))
                .flatMap(r -> stream(r.path("release_dates"))).map(r -> text(r, "certification")).filter(c -> c != null).findFirst().orElse(null);
        List<JsonNode> trailers = new ArrayList<>(stream(n.path("videos").path("results"))
                .filter(v -> "YouTube".equals(v.path("site").asText()) && "Trailer".equals(v.path("type").asText())).toList());
        trailers.sort(Comparator.comparing(v -> !"vi".equals(v.path("iso_639_1").asText())));
        String trailer = trailers.isEmpty() ? null : "https://www.youtube.com/watch?v=" + trailers.get(0).path("key").asText();
        return new MovieData(text(n, "title"), genre.isEmpty() ? null : genre, runtime > 0 ? runtime : null,
                Math.round(n.path("vote_average").asDouble(0) * 10) / 10.0, age, status, overview, poster, trailer, null,
                SOURCE + n.path("id").asLong());
    }

    private static Stream<JsonNode> stream(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false);
    }

    private static String text(JsonNode n, String field) {
        JsonNode v = n.path(field);
        return !v.isTextual() || v.asText().isBlank() ? null : v.asText().trim();
    }

    /** Bỏ dấu tiếng Việt: cửa sổ lệnh Windows thường không dùng UTF-8, in có dấu sẽ thành ký tự lỗi. */
    private static void banner(String title, String detail) {
        String line = "=".repeat(90);
        log.warn("\n{}\n  {}\n  {}\n{}", line, noAccent(title), noAccent(detail), line);
    }

    static String noAccent(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'D');
    }
}
