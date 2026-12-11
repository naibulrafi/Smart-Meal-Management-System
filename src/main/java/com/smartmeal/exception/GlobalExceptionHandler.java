package com.smartmeal.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import com.smartmeal.controller.AuthController;
import com.smartmeal.controller.MealController;
import com.smartmeal.controller.MemberController;
import com.smartmeal.controller.MoneyController;
import com.smartmeal.controller.ReportController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Turns Java exceptions into clean JSON error responses.
 *
 * <p>
 * SYLLABUS ----- Exception handling in a web application: instead of every
 * controller repeating try/catch, one central class handles all exceptions.
 * Spring calls the right method based on the exception type.
 * </p>
 *
 * <p>
 * The web interface reads {@code message} and shows it in a dialog, so the
 * user sees "Deposit must be greater than zero" instead of a stack trace.
 * </p>
 *
 * <p>
 * Scoped to {@code /api/**}: the advice returns JSON, so without a scope it
 * would also swallow errors from the Thymeleaf pages. There Spring Boot's own
 * error handling renders {@code templates/error/404.html} and friends instead.
 * </p>
 */
@RestControllerAdvice(assignableTypes = {
        AuthController.class, MemberController.class, MealController.class,
        MoneyController.class, ReportController.class
})
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(field -> field.getField() + ": " + field.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return body(HttpStatus.BAD_REQUEST, message, "Validation error");
    }

    /** Our custom business exceptions. */
    @ExceptionHandler(MealManagerException.class)
    public ResponseEntity<Map<String, Object>> handleDomain(MealManagerException e) {
        HttpStatus status = (e instanceof UserNotFoundException) ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST;
        return body(status, e.getMessage(), e.getClass().getSimpleName());
    }

    /**
     * Login offers etc. are wrapped as IllegalArgumentException by the services.
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException e) {
        Throwable cause = e.getCause();
        String type = cause instanceof MealManagerException ? cause.getClass().getSimpleName()
                : "IllegalArgumentException";
        return body(HttpStatus.BAD_REQUEST, e.getMessage(), type);
    }

    /** A missing row -> HTTP 404. */
    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(NotFoundException e) {
        return body(HttpStatus.NOT_FOUND, e.getMessage(), "NotFound");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleStatus(ResponseStatusException e) {
        return body(HttpStatus.valueOf(e.getStatusCode().value()),
                e.getReason() == null ? e.getMessage() : e.getReason(), "ResponseStatusException");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception e) {
        return body(HttpStatus.INTERNAL_SERVER_ERROR,
                "Unexpected server error: " + e.getMessage(), e.getClass().getSimpleName());
    }

    private ResponseEntity<Map<String, Object>> body(HttpStatus status, String message, String type) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("type", type);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
