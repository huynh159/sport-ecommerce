package com.smart.sport.exception;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, String>> handle(ApiException e) {
        return ResponseEntity.status(e.getStatus()).body(ApiException.body(e.getMessage()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, String>> handle(HttpMessageNotReadableException e) {
        return error(400, "Dữ liệu gửi lên không hợp lệ");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<Map<String, String>> handle(MethodArgumentTypeMismatchException e) {
        return error(400, e.getName() + " không hợp lệ");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, String>> handle(DataIntegrityViolationException e) {
        log.warn("Vi pham rang buoc du lieu: {}", e.getMostSpecificCause().getMessage());
        return error(409, "Dữ liệu bị trùng, quá dài hoặc tham chiếu không tồn tại");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, String>> handle(Exception e) {
        // Loi cua Spring MVC (404, 405, 415...) da co san ma HTTP
        if (e instanceof ErrorResponse response) {
            return error(response.getStatusCode().value(), String.valueOf(response.getBody().getDetail()));
        }
        log.error("Loi khong mong doi", e);
        return error(500, "Lỗi hệ thống, vui lòng thử lại sau");
    }

    private static ResponseEntity<Map<String, String>> error(int status, String message) {
        return ResponseEntity.status(status).body(ApiException.body(message));
    }
}
