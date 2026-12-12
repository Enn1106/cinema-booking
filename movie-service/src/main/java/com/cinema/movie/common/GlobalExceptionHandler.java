package com.cinema.movie.common;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;

/** Khuôn lỗi chung: timestamp, status, code, message, path. */
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private ResponseEntity<Map<String, Object>> body(int status, String code, String message, HttpServletRequest req) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("timestamp", Instant.now().toString());
        m.put("status", status);
        m.put("code", code);
        m.put("message", message);
        m.put("path", req.getRequestURI());
        return ResponseEntity.status(status).body(m);
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> api(ApiException e, HttpServletRequest req) {
        return body(e.status, e.code, e.getMessage(), req);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> invalid(MethodArgumentNotValidException e, HttpServletRequest req) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .reduce((a, b) -> a + "; " + b).orElse("Dữ liệu không hợp lệ");
        return body(400, "VALIDATION_ERROR", msg, req);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> unreadable(HttpMessageNotReadableException e, HttpServletRequest req) {
        return body(400, "VALIDATION_ERROR", "Nội dung yêu cầu không đọc được", req);
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> tooLarge(org.springframework.web.multipart.MaxUploadSizeExceededException e, HttpServletRequest req) {
        return body(413, "PAYLOAD_TOO_LARGE", "Ảnh quá lớn (tối đa 5MB mỗi ảnh)", req);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> other(Exception e, HttpServletRequest req) {
        // Lỗi chuẩn của Spring MVC (404 không có đường dẫn, 405 sai method, 415...) giữ nguyên mã HTTP.
        if (e instanceof org.springframework.web.ErrorResponse er) {
            int st = er.getStatusCode().value();
            return body(st, st == 404 ? "NOT_FOUND" : st == 405 ? "METHOD_NOT_ALLOWED" : "REQUEST_ERROR", "Yêu cầu không hợp lệ", req);
        }
        if (e instanceof org.springframework.beans.TypeMismatchException) {
            return body(400, "VALIDATION_ERROR", "Tham số có kiểu dữ liệu không hợp lệ", req);
        }
        log.error("Lỗi không mong đợi", e);
        return body(500, "INTERNAL_ERROR", "Lỗi hệ thống", req);
    }
}
