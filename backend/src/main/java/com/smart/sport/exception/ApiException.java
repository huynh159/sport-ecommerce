package com.smart.sport.exception;

import java.util.Map;

/** Loi nghiep vu kem ma HTTP. Tra ca "error" va "message" vi frontend doc ca hai ten. */
public class ApiException extends RuntimeException {

    private final int status;

    public ApiException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }

    public static Map<String, String> body(String message) {
        return Map.of("error", message, "message", message);
    }
}
