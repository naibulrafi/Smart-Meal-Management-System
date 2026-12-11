package com.smartmeal.exception;

/**
 * Thrown when an amount of money is invalid (negative, zero where it must not
 * be, or larger than the member's balance).
 */
public class InvalidAmountException extends MealManagerException {

    private static final long serialVersionUID = 1L;

    public InvalidAmountException(String message) {
        super(message);
    }

    public InvalidAmountException(String message, Throwable cause) {
        super(message, cause);
    }
}
