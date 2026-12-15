package com.cinema.movie.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MovieSyncTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void docDuTruongPhim() throws Exception {
        var n = mapper.readTree("""
                {"id":7,"title":"A","runtime":125,"vote_average":5.678,"overview":"",
                 "genres":[{"name":"Phim Kinh Dị"},{"name":"Phim Chính Kịch"}],
                 "translations":{"translations":[{"iso_639_1":"en","data":{"overview":"English"}}]},
                 "release_dates":{"results":[{"iso_3166_1":"US","release_dates":[{"certification":"R"}]},
                   {"iso_3166_1":"VN","release_dates":[{"certification":""},{"certification":"T18"}]}]},
                 "videos":{"results":[{"site":"YouTube","type":"Trailer","key":"en1","iso_639_1":"en"},
                   {"site":"YouTube","type":"Trailer","key":"vi1","iso_639_1":"vi"}]}}""");
        assertEquals(new MovieData("A", "Kinh Dị, Chính Kịch", 125, 5.7, "T18", "NOW_SHOWING", "English", "p.jpg",
                "https://www.youtube.com/watch?v=vi1", null, "https://www.themoviedb.org/movie/7"), MovieSync.toData(n, "NOW_SHOWING", "p.jpg"));
    }

    @Test
    void thieuThongTinThiDeTrong() throws Exception {
        var n = mapper.readTree("{\"id\":7,\"title\":\"A\",\"runtime\":0,\"overview\":null}");
        assertEquals(new MovieData("A", null, null, 0.0, null, "COMING_SOON", null, null, null, null, "https://www.themoviedb.org/movie/7"),
                MovieSync.toData(n, "COMING_SOON", null));
    }

    @Test
    void docTokenTuEnv(@TempDir Path dir) throws Exception {
        Path env = dir.resolve(".env");
        assertEquals("", MovieSync.tokenFromEnvFile(env));
        Files.writeString(env, "DB_PASSWORD=x\nTMDB_TOKEN=\"a.b.c\"\n");
        assertEquals("a.b.c", MovieSync.tokenFromEnvFile(env));
        Files.writeString(env, "\uFEFFTMDB_TOKEN=a.b.c\r\nDB_PASSWORD=x\r\n"); // Notepad trên Windows: BOM và CRLF
        assertEquals("a.b.c", MovieSync.tokenFromEnvFile(env));
    }

    @Test
    void thongBaoChiGomAscii() {
        assertEquals("DONG BO PHIM DUNG, mat mang", MovieSync.noAccent("ĐỒNG BỘ PHIM DỪNG, mất mạng"));
    }
}
