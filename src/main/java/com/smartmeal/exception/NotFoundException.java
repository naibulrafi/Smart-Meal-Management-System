package com.smartmeal.exception;

/**
 * Runtime version of "not found", used by the Spring services.
 *
 * <p>
 * The checked {@link UserNotFoundException} stays in the pure-Java model;
 * Spring's transaction management and the web layer work more naturally with a
 * runtime exception, which {@code GlobalExceptionHandler} maps to HTTP 404.
 * </p>
 */
public class NotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public NotFoundException(String message) {
        super(message);
    }
}
