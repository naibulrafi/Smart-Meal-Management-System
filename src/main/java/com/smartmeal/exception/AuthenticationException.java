package com.smartmeal.exception;

/** Thrown when a password or username is wrong. */
public class AuthenticationException extends MealManagerException {

    private static final long serialVersionUID = 1L;

    public AuthenticationException(String message) {
        super(message);
    }
}
