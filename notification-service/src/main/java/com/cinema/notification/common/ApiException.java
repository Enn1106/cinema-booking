package com.cinema.notification.common;

/** Lỗi nghiệp vụ có mã HTTP và mã lỗi thống nhất cho mọi dịch vụ. */
public class ApiException extends RuntimeException {
    public final int status;
    public final String code;

    public ApiException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
}
