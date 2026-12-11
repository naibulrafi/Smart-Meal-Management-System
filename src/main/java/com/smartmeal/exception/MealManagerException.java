package com.smartmeal.exception;

/**
 * Root of the application's own exception hierarchy.
 *
 * <p>
 * SYLLABUS ----- Custom Exceptions (Final). We do not want our business
 * rules to throw generic {@code RuntimeException} - a caller cannot tell what
 * went wrong. Every error in this project extends {@code MealManagerException}
 * so a UI or controller can catch <em>one</em> type and handle all domain
 * errors together.
 * </p>
 *
 * <p>
 * It is a <em>checked</em> exception (extends {@code Exception}) because the
 * caller can realistically recover from these problems.
 * </p>
 */
public class MealManagerException extends Exception {

    private static final long serialVersionUID = 1L;

    public MealManagerException(String message) {
        super(message);
    }

    public MealManagerException(String message, Throwable cause) {
        super(message, cause);
    }
}
