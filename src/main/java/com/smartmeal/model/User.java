package com.smartmeal.model;

import com.smartmeal.util.PasswordHasher;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Abstract base class of every person in the system.
 *
 * <p>
 * SYLLABUS ----- Abstraction (Midterm/Final): {@code User} cannot be
 * instantiated ({@code new User(...)} does not compile). It defines the
 * <em>common state</em> (id, username, password, full name, contact) and the
 * <em>common behaviour</em> ({@link #canManageMeals()}, {@link #getRole()}),
 * while leaving the parts that differ per role abstract:
 * {@link #getRoleName()}, {@link #getDashboardTitle()},
 * {@link #describePermissions()}.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Generalization (IS-A): {@code Admin}, {@code Manager},
 * {@code Member} and {@code Staff} are all {@code User}s, so one collection
 * {@code List<User>} can hold all of them and {@code getRoleName()} can be
 * called polymorphically on each element.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Encapsulation: every field is {@code private}; validation
 * of the username/password happens inside the setters so an invalid object can
 * never be created.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Constructor chaining {@code this(...)}: see
 * {@link #User(Long, String, String, String, String)} and
 * {@link #User(String, String, String, String)}. The {@code super(...)}
 * keyword is used by the subclasses to call this constructor.
 * </p>
 */
public abstract class User implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String username;

    /** Never stored in plain text - see {@link PasswordHasher}. */
    private String passwordHash;

    private String fullName;

    private String phone;

    private LocalDateTime createdAt;

    /**
     * Full constructor. A {@code null} id means "not saved yet".
     */
    public User(Long id, String username, String passwordHash, String fullName, String phone) {
        // constructor chaining: call the 4-argument constructor of THIS class
        this(username, passwordHash, fullName, phone);
        this.id = id;
    }

    /**
     * Constructor for a brand new user (no id yet).
     */
    public User(String username, String passwordHash, String fullName, String phone) {
        // validation-first design: a User object is always in a valid state
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username must not be empty");
        }
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Full name must not be empty");
        }
        this.username = username.trim();
        this.passwordHash = passwordHash;
        this.fullName = fullName.trim();
        this.phone = phone;
        this.createdAt = LocalDateTime.now();
    }

    // ------------------------------------------------------------------
    // Abstract methods - every subclass MUST provide its own behaviour.
    // ------------------------------------------------------------------
    /** Role name shown in the UI: "ADMIN", "MANAGER", "MEMBER", "STAFF". */
    public abstract String getRoleName();

    /** Title of the dashboard this user should see after login. */
    public abstract String getDashboardTitle();

    /** One-line description of what this role may do. */
    public abstract String describePermissions();

    /**
     * A short tag that is stored in the database and sent in the login response.
     *
     * <p>SYLLABUS ----- Advanced Inheritance / {@code super} keyword: every
     * subclass calls {@code super.getRole()} to reuse the parent implementation,
     * then wraps the result in its own way.  This is the "template method"
     * style of overriding.</p>
     */
    public String getRole() {
        return getRoleName();
    }

    // ------------------------------------------------------------------
    // Concrete (shared) behaviour - inherited by every subclass.
    // ------------------------------------------------------------------
    /** Only admins/manager-style roles may edit the meal book. */
    public boolean canManageMeals() {
        return false;
    }

    /** Only admins may add or remove members. */
    public boolean canManageMembers() {
        return false;
    }

    /** True for users that only see their own data (no admin fields). */
    public boolean isAdminLevel() {
        return canManageMeals();
    }

    /** Simple check used by the login service. */
    public boolean passwordMatches(String rawPassword) {
        return PasswordHasher.matches(rawPassword, this.passwordHash);
    }

    public void changePassword(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < 4) {
            throw new IllegalArgumentException("Password must contain at least 4 characters");
        }
        this.passwordHash = PasswordHasher.hash(rawPassword);
    }

    // ------------------------------------------------------------------
    // Encapsulation: private fields + public getters (no blind setters).
    // ------------------------------------------------------------------
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Full name must not be empty");
        }
        this.fullName = fullName.trim();
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    // ------------------------------------------------------------------
    // Java Object class
    // ------------------------------------------------------------------
    @Override
    public String toString() {
        return getRoleName() + "#" + id + "(" + username + ", " + fullName + ")";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            // involves getClass(), so an Admin never equals a Member
            return false;
        }
        User other = (User) obj;
        return Objects.equals(username, other.username);
    }

    @Override
    public int hashCode() {
        return Objects.hash(username);
    }
}
