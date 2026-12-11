package com.smartmeal.exception;

/**
 * Thrown when a caller tries an operation his/her role is not allowed to do.
 */
public class AccessDeniedException extends MealManagerException {

    private static final long serialVersionUID = 1L;

    public AccessDeniedException(String message) {
        super(message);
    }
}
