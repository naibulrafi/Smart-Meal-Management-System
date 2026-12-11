package com.smartmeal.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/**
 * The meals a member ate on ONE day.
 *
 * <p>
 * SYLLABUS ----- Composition: a meal record is <em>part of</em> a
 * {@link Member}. It is meaningless without its owner (a "breakfast count" that
 * belongs to nobody is garbage), so the reference to the member is
 * {@code final} and required by the constructor - in UML that is composition
 * (filled diamond) from {@code Member} to {@code MealRecord}.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Method overloading: {@link #setMeals(int)} and
 * {@link #setMeals(int, int, int)}.
 * </p>
 */
public class MealRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    /** COMPOSITION: mandatory, final link to the owning member. */
    private final Member member;

    private LocalDate date;
    private int breakfast;
    private int lunch;
    private int dinner;

    public MealRecord(Member member, LocalDate date) {
        this(member, date, 0, 0, 0);
    }

    public MealRecord(Member member, LocalDate date, int breakfast, int lunch, int dinner) {
        if (member == null) {
            throw new IllegalArgumentException("A meal record must belong to a member (composition)");
        }
        if (date == null) {
            throw new IllegalArgumentException("A meal record needs a date");
        }
        if (breakfast < 0 || lunch < 0 || dinner < 0) {
            throw new IllegalArgumentException("Meal counts cannot be negative");
        }
        this.member = member;
        this.date = date;
        this.breakfast = breakfast;
        this.lunch = lunch;
        this.dinner = dinner;
    }

    public MealRecord(Long id, Member member, LocalDate date, int breakfast, int lunch, int dinner) {
        this(member, date, breakfast, lunch, dinner);
        this.id = id;
    }

    // ---------------- Compile-time polymorphism (overloading) ----------------
    /** Set all three meals at once. */
    public void setMeals(int breakfast, int lunch, int dinner) {
        if (breakfast < 0 || lunch < 0 || dinner < 0) {
            throw new IllegalArgumentException("Meal counts cannot be negative");
        }
        this.breakfast = breakfast;
        this.lunch = lunch;
        this.dinner = dinner;
    }

    /** Set the same count for all three meals (e.g. "full day = 1,1,1"). */
    public void setMeals(int fullDayCount) {
        setMeals(fullDayCount, fullDayCount, fullDayCount);
    }

    public int getTotalMeals() {
        return breakfast + lunch + dinner;
    }

    public boolean hasMeals() {
        return getTotalMeals() > 0;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Member getMember() {
        return member;
    }

    public LocalDate getDate() {
        return date;
    }

    public int getBreakfast() {
        return breakfast;
    }

    public int getLunch() {
        return lunch;
    }

    public int getDinner() {
        return dinner;
    }

    @Override
    public String toString() {
        return "MealRecord{" + date + ", " + member.getUsername()
                + ", b=" + breakfast + " l=" + lunch + " d=" + dinner + "}";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        MealRecord other = (MealRecord) obj;
        // two meal records are the same logical record if the same member ate on
        // the same day
        return Objects.equals(member.getUsername(), other.member.getUsername())
                && Objects.equals(date, other.date);
    }

    @Override
    public int hashCode() {
        return Objects.hash(member.getUsername(), date);
    }
}
