package com.smartmeal.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * JPA entity for a registered account (one row per admin / manager / member /
 * staff member).
 *
 * <p>
 * Tables are created automatically by Hibernate ({@code ddl-auto=update} on
 * MySQL, {@code create-drop} on H2). See {@code application-mysql.properties}.
 * </p>
 */
@Entity
@Table(name = "app_user", uniqueConstraints = @UniqueConstraint(name = "uk_user_username", columnNames = "username"))
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String username;

    /** BCrypt hash (legacy SHA-256 hashes are upgraded at next successful login). */
    @Column(nullable = false, length = 80)
    private String passwordHash;

    @Column(nullable = false, length = 100)
    private String fullName;

    @Column(length = 20)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private UserRole role;

    @Column(length = 120)
    private String messName; // ADMINS only

    @Column(length = 12)
    private String roomNo; // MEMBERS only

    @Column(length = 30)
    private String jobTitle; // STAFF only

    /**
     * Which mess this account belongs to: the user id of the mess owner
     * (super admin or an approved manager). The owner themself also carries
     * their own id here. Null only on legacy rows before the startup
     * backfill assigns them to the super admin's mess.
     */
    private Long messOwnerId;

    /**
     * Subscription end date for a mess-owning manager (null for the super
     * admin, co-managers and members). After this date the whole mess is
     * locked out until the super admin extends the subscription.
     */
    private LocalDate subscriptionEndsAt;

    private boolean active = true;

    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public String getMessName() {
        return messName;
    }

    public void setMessName(String messName) {
        this.messName = messName;
    }

    public String getRoomNo() {
        return roomNo;
    }

    public void setRoomNo(String roomNo) {
        this.roomNo = roomNo;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
    }

    public Long getMessOwnerId() {
        return messOwnerId;
    }

    public void setMessOwnerId(Long messOwnerId) {
        this.messOwnerId = messOwnerId;
    }

    public LocalDate getSubscriptionEndsAt() {
        return subscriptionEndsAt;
    }

    public void setSubscriptionEndsAt(LocalDate subscriptionEndsAt) {
        this.subscriptionEndsAt = subscriptionEndsAt;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
