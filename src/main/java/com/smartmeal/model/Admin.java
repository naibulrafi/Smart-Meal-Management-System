package com.smartmeal.model;

import com.smartmeal.interfaces.Notifiable;

/**
 * The mess administrator: full access to members, money, meals and reports.
 *
 * <p>
 * SYLLABUS ----- Inheritance (IS-A): {@code Admin extends User}.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Advanced Inheritance / {@code super} keyword: the
 * constructor below chains to the parent constructor with {@code super(...)}.
 * Notice that {@code super(...)} MUST be the first statement of the
 * constructor.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Runtime polymorphism (method overriding): {@code Admin}
 * overrides {@link #getRoleName()}, {@link #getDashboardTitle()},
 * {@link #describePermissions()} and {@link #canManageMembers()}.
 * </p>
 */
public class Admin extends User implements Notifiable {

    private static final long serialVersionUID = 1L;

    /** The mess this admin belongs to, e.g. "CSE Hostel - Block B". */
    private String messName;

    public Admin(String username, String passwordHash, String fullName, String phone, String messName) {
        super(username, passwordHash, fullName, phone); // super keyword -> User(...)
        this.messName = messName;
    }

    public Admin(Long id, String username, String passwordHash, String fullName, String phone, String messName) {
        super(id, username, passwordHash, fullName, phone);
        this.messName = messName;
    }

    @Override
    public String getRoleName() {
        return "ADMIN";
    }

    /** Uses the SUPER keyword: the admin role is the parent role, in upper case. */
    @Override
    public String getRole() {
        return super.getRole().toUpperCase();
    }

    @Override
    public String getDashboardTitle() {
        return "Admin Dashboard - " + (messName == null ? "Mess" : messName);
    }

    @Override
    public String describePermissions() {
        return "Full access: manage members, meals, deposits, bazar & other expenses, "
                + "meal rates, balances, transactions and monthly reports.";
    }

    @Override
    public boolean canManageMeals() {
        return true;
    }

    @Override
    public boolean canManageMembers() {
        return true;
    }

    // ---------------- Notifiable ----------------
    @Override
    public String getNotificationChannel() {
        return "ADMIN CONSOLE + EMAIL DIGEST";
    }

    @Override
    public void notify(String message) {
        // In a real system this would send an e-mail. Here we log it.
        System.out.println("[NOTIFY ADMIN " + getUsername() + "] " + message);
    }

    public String getMessName() {
        return messName;
    }

    public void setMessName(String messName) {
        this.messName = messName;
    }

    @Override
    public String toString() {
        return "Admin{" + super.toString() + ", mess='" + messName + "'}";
    }
}
