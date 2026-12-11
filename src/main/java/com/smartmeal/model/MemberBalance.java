package com.smartmeal.model;

import com.smartmeal.interfaces.Payable;
import com.smartmeal.util.MoneyUtils;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Running money summary of one member.
 *
 * <p>
 * SYLLABUS ----- Composition: this class exists only as a part of
 * {@link Member}. The member creates it internally ({@code new
 * MemberBalance()}), never shares it with another member, and when the member
 * is deleted the balance disappears with it. "Part cannot exist without the
 * whole" = composition (filled diamond in UML).
 * </p>
 *
 * <p>
 * Balance rules (textbook mess-system maths):
 * </p>
 * 
 * <pre>
 *   mealCost = totalMeals * mealRate
 *   due      = mealCost - totalDeposit        (positive = owes money)
 * </pre>
 */
public class MemberBalance implements Payable, Serializable {

    private static final long serialVersionUID = 1L;

    private BigDecimal totalDeposit = BigDecimal.ZERO;
    private int totalMeals = 0;
    private BigDecimal mealRate = BigDecimal.ZERO;

    /** Adds a deposit amount (caller has already validated it). */
    public void addDeposit(Money amount) {
        if (amount != null) {
            totalDeposit = totalDeposit.add(amount.getAmount());
        }
    }

    public void addMeals(int meals) {
        if (meals > 0) {
            totalMeals += meals;
        }
    }

    /**
     * Adjusts the running meal count by a delta (may be negative when a member
     * corrects yesterday's entry).  The count never drops below zero.
     */
    public void adjustMeals(int delta) {
        int updated = totalMeals + delta;
        totalMeals = Math.max(0, updated);
    }

    public void setMealRate(Money rate) {
        this.mealRate = (rate == null) ? BigDecimal.ZERO : rate.getAmount();
    }

    /** Money cost of all meals this member ate. */
    public Money getMealCost() {
        return MoneyUtils.toMoney(mealRate.multiply(BigDecimal.valueOf(totalMeals)));
    }

    public Money getTotalDeposit() {
        return MoneyUtils.toMoney(totalDeposit);
    }

    /**
     * Positive -> the member still owes money.
     * Negative -> the member paid too much and gets a refund.
     */
    @Override
    public Money getDueAmount() {
        return getMealCost().minus(getTotalDeposit());
    }

    public Money currentDue() {
        return getDueAmount();
    }

    @Override
    public void pay(Money amount) {
        addDeposit(amount);
    }

    @Override
    public String getPaymentSummary() {
        return summary();
    }

    /** Example: "deposit 3000.00 | meals 45 @ 70.5000 = 3172.50 | due 172.50". */
    public String summary() {
        return "deposit " + MoneyUtils.format(totalDeposit)
                + " | meals " + totalMeals + " @ " + MoneyUtils.format(mealRate)
                + " = " + getMealCost()
                + " | due " + getDueAmount();
    }

    public int getTotalMeals() {
        return totalMeals;
    }

    public Money getMealRate() {
        return MoneyUtils.toMoney(mealRate);
    }

    @Override
    public String toString() {
        return summary();
    }
}
