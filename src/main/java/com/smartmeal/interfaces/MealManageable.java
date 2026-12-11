package com.smartmeal.interfaces;

import com.smartmeal.exception.InvalidMealException;
import com.smartmeal.exception.UserNotFoundException;
import com.smartmeal.model.MealRecord;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Contract for whoever manages the daily meal book.
 *
 * <p>
 * SYLLABUS ----- Interfaces (Final). {@code throws InvalidMealException}
 * on the interface method is a <em>checked exception declaration</em>: every
 * implementer must either handle it or declare it again.
 * </p>
 */
public interface MealManageable {

    int MAX_MEALS_PER_DAY = 3; // constant field of an interface (implicitly public static final)

    /**
     * Add / update the meal record of a member for one day.
     *
     * @throws InvalidMealException  if the day is in the future or so old that
     *                               the meal book is already closed
     * @throws UserNotFoundException if no member has this id
     */
    MealRecord recordMeal(Long memberId, LocalDate date,
            int breakfast, int lunch, int dinner)
            throws InvalidMealException, UserNotFoundException;

    /** All meal records of one member, newest first. */
    List<MealRecord> mealsOf(Long memberId);

    /** Total meals (breakfast + lunch + dinner) of one member in a month. */
    BigDecimal totalMealsOf(Long memberId, int year, int month);
}
