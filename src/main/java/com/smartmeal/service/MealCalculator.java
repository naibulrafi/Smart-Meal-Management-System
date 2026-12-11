package com.smartmeal.service;

import com.smartmeal.model.Money;
import com.smartmeal.util.MoneyUtils;

import java.math.BigDecimal;

/**
 * The heart of the mess maths: turning a total expense into a per-meal rate.
 *
 * <pre>
 *   mealRate = totalExpense / totalMeals
 *   memberCost = memberMeals * mealRate
 *   memberDue  = memberCost - memberDeposits
 * </pre>
 *
 * <p>
 * SYLLABUS ----- Compile-time polymorphism (overloading): three versions of
 * {@link #calculateMealRate}: {@code (Money, int)}, {@code (BigDecimal, int)}
 * and {@code (String, int)}. Same name, different parameter types.
 * </p>
 *
 * <p>
 * SYLLABUS ----- BigDecimal everywhere: a division like 5000/73 has no
 * exact decimal form, so we always specify a scale and a rounding mode
 * ({@code HALF_UP}, the "school" rounding).
 * </p>
 */
public final class MealCalculator {

    private MealCalculator() {
    }

    /** Version 1: Money expense and an int meal count (the usual call). */
    public static Money calculateMealRate(Money totalExpense, int totalMeals) {
        BigDecimal expense = (totalExpense == null) ? BigDecimal.ZERO : totalExpense.getAmount();
        return calculateMealRate(expense, totalMeals);
    }

    /** Version 2: raw BigDecimal expense. */
    public static Money calculateMealRate(BigDecimal totalExpense, int totalMeals) {
        if (totalMeals <= 0) {
            return Money.zero(); // nobody ate -> no rate yet (avoids division by zero)
        }
        BigDecimal rate = MoneyUtils.safeDivide(totalExpense, BigDecimal.valueOf(totalMeals),
                MoneyUtils.RATE_SCALE);
        return new Money(rate);
    }

    /** Version 3: expense typed by the user as text (from a web form). */
    public static Money calculateMealRate(String totalExpense, int totalMeals) {
        return calculateMealRate(MoneyUtils.toMoney(totalExpense), totalMeals);
    }

    /** Cost of one member's meals at a given rate. */
    public static Money memberMealCost(int memberMeals, Money mealRate) {
        return mealRate.multiply(memberMeals);
    }

    /** What one member must pay (or get back, when negative). */
    public static Money memberDue(int memberMeals, Money mealRate, Money totalDeposit) {
        return memberMealCost(memberMeals, mealRate).minus(totalDeposit);
    }
}
