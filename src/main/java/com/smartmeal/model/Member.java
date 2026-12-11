package com.smartmeal.model;

import com.smartmeal.exception.InvalidAmountException;
import com.smartmeal.exception.InvalidMealException;
import com.smartmeal.interfaces.Notifiable;
import com.smartmeal.interfaces.Payable;
import com.smartmeal.util.MoneyUtils;

import java.math.BigDecimal;

/**
 * A mess member who eats meals and pays a monthly bill.
 *
 * <p>
 * SYLLABUS ----- Inheritance: {@code Member extends User}.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Interfaces: {@code Member implements Payable, Notifiable}
 * - two different contracts in one class. {@link #getDueAmount()},
 * {@link #pay(com.smartmeal.model.Money)} and the notification methods must be
 * implemented here.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Aggregation: a member is <em>linked</em> to a
 * {@link Manager} (the manager supervises the member) but the manager exists
 * independently - if the member leaves, the manager stays. This is a "has-a"
 * relationship with <em>independent life cycles</em> = aggregation.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Composition: the {@link #balance} is created and owned by
 * the member itself, it is not passed in from outside - see
 * {@link MemberBalance}.
 * </p>
 */
public class Member extends User implements Payable, Notifiable {

    private static final long serialVersionUID = 1L;

    private String roomNo;

    /** 0 = inactive, 1 = active. */
    private boolean active = true;

    /**
     * AGGREGATION: the supervising manager. The manager object can exist
     * without this member (life cycles are independent).
     */
    private Manager supervisor;

    /**
     * COMPOSITION: the balance belongs completely to the member; it is
     * constructed inside this class and cannot exist on its own.
     */
    private final MemberBalance balance;

    public Member(String username, String passwordHash, String fullName, String phone, String roomNo) {
        super(username, passwordHash, fullName, phone); // super -> User(...)
        this.roomNo = roomNo;
        this.balance = new MemberBalance(); // composition
    }

    public Member(Long id, String username, String passwordHash, String fullName,
            String phone, String roomNo, boolean active) {
        super(id, username, passwordHash, fullName, phone);
        this.roomNo = roomNo;
        this.active = active;
        this.balance = new MemberBalance();
    }

    // ------------------------------------------------------------------
    // Abstract methods from User - overridden (runtime polymorphism)
    // ------------------------------------------------------------------
    @Override
    public String getRoleName() {
        return "MEMBER";
    }

    /** SUPER keyword on a method: the member role is the parent tag plus an id. */
    @Override
    public String getRole() {
        return super.getRole() + "-" + (getId() == null ? "new" : getId());
    }

    @Override
    public String getDashboardTitle() {
        return "My Meal Dashboard - " + getFullName();
    }

    @Override
    public String describePermissions() {
        return "View own meals, deposits, balance, meal rate, transaction history and monthly reports.";
    }

    // ------------------------------------------------------------------
    // Payable implementation
    // ------------------------------------------------------------------
    @Override
    public Money getDueAmount() {
        return balance.currentDue();
    }

    @Override
    public void pay(Money amount) {
        if (amount == null || !amount.isPositive()) {
            throw new IllegalArgumentException("Payment must be a positive amount");
        }
        balance.addDeposit(amount);
    }

    @Override
    public String getPaymentSummary() {
        return getFullName() + " -> " + balance.summary();
    }

    // ------------------------------------------------------------------
    // Notifiable implementation
    // ------------------------------------------------------------------
    @Override
    public String getNotificationChannel() {
        return "MEMBER APP INBOX";
    }

    @Override
    public void notify(String message) {
        System.out.println("[NOTIFY MEMBER " + getUsername() + "] " + message);
    }

    // ------------------------------------------------------------------
    // Domain behaviour (throws custom exceptions)
    // ------------------------------------------------------------------
    /**
     * Adds a deposit after validating the amount.
     *
     * @throws InvalidAmountException when the amount is zero or negative
     */
    public void addDeposit(Money amount) throws InvalidAmountException {
        if (amount == null || !amount.isPositive()) {
            throw new InvalidAmountException("Deposit amount must be greater than zero (got " + amount + ")");
        }
        balance.addDeposit(amount);
    }

    /**
     * Applies one day of meals to this member's running total.
     *
     * @throws InvalidMealException when a meal count is negative
     */
    public void addMeals(int breakfast, int lunch, int dinner) throws InvalidMealException {
        if (breakfast < 0 || lunch < 0 || dinner < 0) {
            throw new InvalidMealException("Meal counts cannot be negative");
        }
        balance.addMeals(breakfast + lunch + dinner);
    }

    /** Recalculates the due amount from a meal rate (meal count * rate). */
    public void applyMealRate(Money mealRate) {
        balance.setMealRate(mealRate);
    }

    public MemberBalance getBalance() {
        return balance;
    }

    // ------------------------------------------------------------------
    // Aggregation accessors
    // ------------------------------------------------------------------
    public Manager getSupervisor() {
        return supervisor;
    }

    public void setSupervisor(Manager supervisor) {
        this.supervisor = supervisor;
    }

    // ------------------------------------------------------------------
    // Encapsulation
    // ------------------------------------------------------------------
    public String getRoomNo() {
        return roomNo;
    }

    public void setRoomNo(String roomNo) {
        this.roomNo = roomNo;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public String toString() {
        return "Member{" + super.toString() + ", room='" + roomNo + "', active=" + active
                + ", " + balance.summary() + "}";
    }

    /** Convenience factory used by tests and demo data. */
    public static Money moneyOf(String text) {
        return MoneyUtils.toMoney(new BigDecimal(text));
    }
}
