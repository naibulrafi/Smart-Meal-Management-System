package com.smartmeal.exception;

/** Thrown when a user cannot be found by id, username or email. */
public class UserNotFoundException extends MealManagerException {

    private static final long serialVersionUID = 1L;

    public UserNotFoundException(String message) {
        super(message);
    }
}
