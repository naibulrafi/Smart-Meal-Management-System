package com.smartmeal.entity;

import jakarta.persistence.*;

import java.time.LocalDate;

/**
 * Daily meals of one member (one row per member per day).
 *
 * <p>
 * SYLLABUS ----- One-to-Many association:
 * {@code UserEntity 1 --- * MealEntity}.
 * The foreign key is a numeric column, not a Java object reference - the
 * database world and the object world are linked by JPA.
 * </p>
 */
@Entity
@Table(name = "meal_record", uniqueConstraints = @UniqueConstraint(name = "uk_meal_member_date", columnNames = {
        "member_id", "meal_date" }))
public class MealEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    /** Mess this record belongs to (owner's user id); scopes every query. */
    private Long messOwnerId;

    @Column(name = "meal_date", nullable = false)
    private LocalDate mealDate;

    private int breakfast;
    private int lunch;
    private int dinner;

    /** How this meal will be charged: BREAKFAST, LUNCH, DINNER or SPECIAL. */
    @Column(length = 40)
    private String note;

    public MealEntity() {
    }

    public MealEntity(Long memberId, LocalDate mealDate, int breakfast, int lunch, int dinner, String note) {
        this.memberId = memberId;
        this.mealDate = mealDate;
        this.breakfast = breakfast;
        this.lunch = lunch;
        this.dinner = dinner;
        this.note = note;
    }

    public int total() {
        return breakfast + lunch + dinner;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public Long getMessOwnerId() {
        return messOwnerId;
    }

    public void setMessOwnerId(Long messOwnerId) {
        this.messOwnerId = messOwnerId;
    }

    public LocalDate getMealDate() {
        return mealDate;
    }

    public void setMealDate(LocalDate mealDate) {
        this.mealDate = mealDate;
    }

    public int getBreakfast() {
        return breakfast;
    }

    public void setBreakfast(int breakfast) {
        this.breakfast = breakfast;
    }

    public int getLunch() {
        return lunch;
    }

    public void setLunch(int lunch) {
        this.lunch = lunch;
    }

    public int getDinner() {
        return dinner;
    }

    public void setDinner(int dinner) {
        this.dinner = dinner;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
