package com.smartmeal.util;

import com.smartmeal.model.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Helper methods for money arithmetic.
 *
 * <p>
 * SYLLABUS ----- Java Basics / Compile-time polymorphism (Method
 * Overloading): {@link #toMoney(BigDecimal)} and {@link #toMoney(String)} have
 * the same name but different parameter lists - the compiler decides which one
 * to call based on the <em>static type</em> of the argument.
 * </p>
 *
 * <p>
 * Why a utility class? It only contains {@code static} methods, so it is
 * never instantiated (private constructor) - this is standard Java practice
 * for "Java components" (like {@code java.lang.Math}).
 * </p>
 */
public final class MoneyUtils {

    /** Money in this project is stored with 2 decimal places (paisa/cents). */
    public static final int MONEY_SCALE = 2;

    /** Meal rates are divided a lot, so we keep more decimals for them. */
    public static final int RATE_SCALE = 4;

    private MoneyUtils() {
        // utility class: no objects needed
    }

    /** Version 1 of the overloaded method - takes a BigDecimal. */
    public static Money toMoney(BigDecimal value) {
        BigDecimal safe = (value == null) ? BigDecimal.ZERO : value;
        return new Money(safe.setScale(MONEY_SCALE, RoundingMode.HALF_UP));
    }

    /** Version 2 of the overloaded method - takes a String (e.g. user input). */
    public static Money toMoney(String text) {
        if (text == null || text.isBlank()) {
            return Money.zero();
        }
        return toMoney(new BigDecimal(text.trim()));
    }

    /** Version 3 - takes a long amount (e.g. an integer typed in a form). */
    public static Money toMoney(long value) {
        return toMoney(BigDecimal.valueOf(value));
    }

    /** Divides safely, returning ZERO when the divisor is zero (no crash). */
    public static BigDecimal safeDivide(BigDecimal numerator, BigDecimal denominator, int scale) {
        if (numerator == null || denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return numerator.divide(denominator, scale, RoundingMode.HALF_UP);
    }

    /** Formats a number as "1234.50". */
    public static String format(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value)
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP)
                .toPlainString();
    }
}
