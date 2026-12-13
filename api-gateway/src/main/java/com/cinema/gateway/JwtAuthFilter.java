package com.cinema.gateway;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Kiểm tra JWT một lần ở cổng vào, rồi truyền danh tính xuống dịch vụ bằng header X-User-*.
 * Header X-User-* do client gửi lên luôn bị xóa để chống giả mạo. Đường /internal/** không bao giờ ra ngoài.
 */
@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {
    private final SecretKey key;

    public JwtAuthFilter(@Value("${app.jwt-secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest req = exchange.getRequest();
        String path = req.getURI().getPath();
        HttpMethod method = req.getMethod();

        if (path.startsWith("/internal")) {
            return reject(exchange, HttpStatus.NOT_FOUND, "NOT_FOUND", "Không tìm thấy");
        }

        Claims claims = parse(req.getHeaders().getFirst("Authorization"));
        boolean hasToken = req.getHeaders().getFirst("Authorization") != null;

        if (claims == null && !isPublic(method, path)) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                    hasToken ? "Token không hợp lệ hoặc đã hết hạn" : "Cần đăng nhập");
        }

        ServerHttpRequest.Builder b = req.mutate().headers(h -> {
            h.remove("X-User-Id");
            h.remove("X-User-Role");
            h.remove("X-User-Name");
            h.remove("X-Internal-Token");
        });
        if (claims != null) {
            String name = String.valueOf(claims.get("name"));
            b.header("X-User-Id", claims.getSubject());
            b.header("X-User-Role", String.valueOf(claims.get("role")));
            b.header("X-User-Name", URLEncoder.encode(name, StandardCharsets.UTF_8));
        }
        return chain.filter(exchange.mutate().request(b.build()).build());
    }

    private Claims parse(String header) {
        if (header == null || !header.startsWith("Bearer ")) return null;
        try {
            return Jwts.parser().verifyWith(key).build().parseSignedClaims(header.substring(7)).getPayload();
        } catch (Exception e) {
            return null;
        }
    }

    private boolean isPublic(HttpMethod method, String path) {
        if (HttpMethod.OPTIONS.equals(method)) return true;
        if (path.startsWith("/docs/") || path.equals("/swagger.html")) return true;
        if (path.startsWith("/api/auth/")) return true;
        // Xem phim, rạp, suất chiếu và sơ đồ ghế không cần đăng nhập; đặt vé thì cần.
        return HttpMethod.GET.equals(method)
                && (path.startsWith("/api/movies") || path.startsWith("/api/posters") || path.startsWith("/api/cinemas") || path.startsWith("/api/showtimes")
                || path.matches("/api/bookings/showtimes/\\d+/seats"));
    }

    private Mono<Void> reject(ServerWebExchange ex, HttpStatus status, String code, String msg) {
        ex.getResponse().setStatusCode(status);
        ex.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String json = "{\"status\":" + status.value() + ",\"code\":\"" + code + "\",\"message\":\"" + msg + "\"}";
        DataBuffer buf = ex.getResponse().bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
        return ex.getResponse().writeWith(Mono.just(buf));
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
