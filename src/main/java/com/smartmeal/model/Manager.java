package com.smartmeal.model;

import java.math.BigDecimal;

/**
 * Supervises members and bazar collection.
 *
 * <p>
 * SYLLABUS ----- Inheritance: {@code Manager extends Member}. Realistic
 * because a mess manager is a member too - he eats meals and has a balance -
 * but has extra duties. (Types of Inheritance: this chain is
 * {@code User -> Member -> Manager}, i.e. <em>multilevel</em> inheritance.)
 * </p>
 *
 * <p>
 * SYLLABUS ----- Constructor chaining: {@code Manager(...)} calls
 * {@code super(...)} which calls {@code Member(...)} which calls
 * {@code User(...)} - a chain of four constructors runs top-down.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Virtual Method Invocation / {@code super} method call:
 * {@link #getRole()} calls {@code super.getRole()} to reuse {@code Member}'s
 * implementation and wraps it with a "MANAGER-" prefix.</p>
 */
public class Manager extends Member {

    private static final long serialVersionUID = 1L;

    /** Budget for a single bazar trip the manager is responsible for. */
    private BigDecimal bazarBudget = BigDecimal.ZERO;

    public Manager(String username, String passwordHash, String fullName, String phone, String roomNo) {
        super(username, passwordHash, fullName, phone, roomNo); // Member(...) -> User(...)
    }

    public Manager(Long id, String username, String passwordHash, String fullName,
            String phone, String roomNo, boolean active) {
        super(id, username, passwordHash, fullName, phone, roomNo, active);
    }

    @Override
    public String getRoleName() {
        return "MANAGER";
    }

    /** SUPER keyword: a manager keeps the member tag from the parent, prefixed by MANAGER-. */
    @Override
    public String getRole() {
        return "MANAGER-" + super.getRole();
    }

    @Override
    public String getDashboardTitle() {
        return "Manager Dashboard - " + getFullName();
    }

    @Override
    public String describePermissions() {
        return "Manage purchases (supervisors of the members), see everyone's meals, "
                + "record bazar purchases and keep the bazar budget.";
    }

    /** Managers may also edit the meal book (but not delete members). */
    @Override
    public boolean canManageMeals() {
        return true;
    }

    @Override
    public String getNotificationChannel() {
        return "MANAGER APP INBOX + SMS";
    }

    @Override
    public void notify(String message) {
        System.out.println("[NOTIFY MANAGER " + getUsername() + "] " + message);
    }

    public BigDecimal getBazarBudget() {
        return bazarBudget;
    }

    public void setBazarBudget(BigDecimal bazarBudget) {
        this.bazarBudget = bazarBudget;
    }

    @Override
    public String toString() {
        return "Manager{" + super.toString() + ", budget=" + bazarBudget + "}";
    }
}
