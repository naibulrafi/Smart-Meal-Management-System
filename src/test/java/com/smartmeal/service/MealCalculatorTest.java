package com.smartmeal.service;

import com.smartmeal.model.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Meal rate and due calculations - the financial core of the project. */
class MealCalculatorTest {

    @Test
    @DisplayName("meal rate = total expense / total meals")
    void mealRate() {
        // 5000 / 200 = 25.0000
        assertEquals("25.00", MealCalculator.calculateMealRate(Money.of(5000), 200).toString());
    }

    @Test
    @DisplayName("division keeps 4 decimal places (HALF_UP), display rounds to 2")
    void rounding() {
        // 100 / 3 = 33.3333...  the RATE keeps 4 decimals so balances stay accurate
        assertEquals("33.3333",
                MealCalculator.calculateMealRate(Money.of(100), 3).getAmount().toPlainString());
        // 100 / 7 = 14.285714... -> 14.2857
        assertEquals("14.2857",
                MealCalculator.calculateMealRate(Money.of(100), 7).getAmount().toPlainString());
        // when shown to a human, money is printed with 2 decimals
        assertEquals("33.33", MealCalculator.calculateMealRate(Money.of(100), 3).toString());
    }

    @Test
    @DisplayName("no meals -> rate is zero, no division by zero crash")
    void zeroMeals() {
        assertEquals(Money.zero(), MealCalculator.calculateMealRate(Money.of(1000), 0));
        assertEquals(Money.zero(), MealCalculator.calculateMealRate((String) "1000", 0));
    }

    @Test
    @DisplayName("the three overloads all produce the same result")
    void overloadsAgree() {
        Money fromMoney = MealCalculator.calculateMealRate(Money.of("6400.00"), 239);
        Money fromString = MealCalculator.calculateMealRate("6400.00", 239);
        assertEquals(fromMoney, fromString);
    }

    @Test
    @DisplayName("member due = meals * rate - deposits")
    void memberDue() {
        Money rate = Money.of("25.00");
        // 40 meals * 25 = 1000, paid 700 -> owes 300
        assertEquals(Money.of(300), MealCalculator.memberDue(40, rate, Money.of(700)));
        // paid too much -> negative due = refund
        assertEquals(Money.of(-200), MealCalculator.memberDue(40, rate, Money.of(1200)));
    }
}
