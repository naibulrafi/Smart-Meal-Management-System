package com.smartmeal.exception;

/** Thrown when a meal record violates the rules of the meal book. */
public class InvalidMealException extends MealManagerException {

    private static final long serialVersionUID = 1L;

    public InvalidMealException(String message) {
        super(message);
    }
}
