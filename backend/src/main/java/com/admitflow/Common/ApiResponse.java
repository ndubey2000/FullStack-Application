package com.admitflow.Common;

import java.time.Instant;

public record ApiResponse<T> (
    boolean success,
    String message,
    T payload,
    Instant timestamp
){
    public ApiResponse(
        boolean success,
        String message,
        T payload
    ){
        this(success, message, payload, Instant.now());
    }
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, "OK", data);
    }

    public static <T> ApiResponse<T> ok(String message, T data) {
        return new ApiResponse<>(true, message, data);
    }

    public static <T> ApiResponse<T> error(String message) {
        return new ApiResponse<>(false, message, null);
    }
}
