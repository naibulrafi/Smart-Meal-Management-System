package com.smartmeal.exception;

/**
 * Thrown when a username is already taken.
 *
 * <p>
 * SYLLABUS ----- Custom Exceptions: this exception is {@code throw}n by
 * {@code AuthService} and {@code declared with throws} on the method signature.
 * </p>
 */
public class DuplicateUserException extends MealManagerException {

    private static final long serialVersionUID = 1L;

    public DuplicateUserException(String username) {
        super("The username '" + username + "' is already registered. Please choose another one.");
    }
}
