package com.smartmeal.service;

import com.smartmeal.entity.UserEntity;
import com.smartmeal.entity.UserRole;
import com.smartmeal.exception.NotFoundException;
import com.smartmeal.repository.MealRepository;
import com.smartmeal.repository.TransactionRepository;
import com.smartmeal.repository.UserRepository;
import com.smartmeal.util.PasswordHasher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Super-admin view over every approved meal manager and their subscription.
 *
 * <p>
 * A "manager" here is a mess owner: role MANAGER whose {@code messOwnerId}
 * is their own id. Co-managers inside someone else's mess are not listed.
 * </p>
 */
@Service
@Transactional
public class SuperAdminService {

    private final UserRepository users;
    private final MealRepository meals;
    private final TransactionRepository transactions;

    public SuperAdminService(UserRepository users, MealRepository meals,
            TransactionRepository transactions) {
        this.users = users;
        this.meals = meals;
        this.transactions = transactions;
    }

    /** One row of the managers table. */
    public record ManagerRow(Long id, String fullName, String username, String phone,
            String messName, java.time.LocalDateTime approvedAt, LocalDate subscriptionEndsAt,
            String status, long memberCount) {
    }

    @Transactional(readOnly = true)
    public List<ManagerRow> managers() {
        return managers(null);
    }

    /**
     * Managers list, optionally filtered by a search text matched against
     * name, username, mobile number and mess name (partial, any case).
     */
    @Transactional(readOnly = true)
    public List<ManagerRow> managers(String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        return users.findByRoleOrderByCreatedAtAsc(UserRole.MANAGER).stream()
                .filter(u -> u.getId().equals(u.getMessOwnerId()))
                .filter(u -> q.isEmpty()
                        || contains(u.getFullName(), q)
                        || contains(u.getUsername(), q)
                        || contains(u.getPhone(), q)
                        || contains(u.getMessName(), q))
                .map(u -> new ManagerRow(u.getId(), u.getFullName(), u.getUsername(), u.getPhone(),
                        u.getMessName(), u.getCreatedAt(), u.getSubscriptionEndsAt(),
                        statusOf(u), Math.max(0, users.countByMessOwnerId(u.getId()) - 1)))
                .toList();
    }

    private static boolean contains(String value, String lowerQuery) {
        return value != null && value.toLowerCase().contains(lowerQuery);
    }

    /** Platform overview numbers for the super admin dashboard. */
    public record PlatformStats(long totalManagers, long activeSubscriptions,
            long expiredSubscriptions, long deactivatedManagers) {
    }

    @Transactional(readOnly = true)
    public PlatformStats platformStats() {
        var rows = managers();
        return new PlatformStats(rows.size(),
                rows.stream().filter(r -> r.status().equals("Active")).count(),
                rows.stream().filter(r -> r.status().equals("Expired")).count(),
                rows.stream().filter(r -> r.status().equals("Deactivated")).count());
    }

    /**
     * Super-admin password reset for a manager who forgot their password.
     * Only mess-owner manager accounts can be reset here; a manager's own
     * members are reset by that manager from their Members page.
     */
    public void resetManagerPassword(Long managerId, String newPassword) {
        UserEntity manager = requireManager(managerId);
        if (newPassword == null || newPassword.isBlank() || newPassword.length() < 4
                || newPassword.length() > 72
                || newPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must be 4 to 72 characters");
        }
        manager.setPasswordHash(PasswordHasher.hash(newPassword));
        users.save(manager);
    }

    private String statusOf(UserEntity manager) {
        if (!manager.isActive()) {
            return "Deactivated";
        }
        if (manager.getSubscriptionEndsAt() != null
                && LocalDate.now().isAfter(manager.getSubscriptionEndsAt())) {
            return "Expired";
        }
        return "Active";
    }

    /** Adds one month, counted from the later of today / current end date. */
    public void extendSubscription(Long managerId) {
        UserEntity manager = requireManager(managerId);
        LocalDate base = manager.getSubscriptionEndsAt() == null
                || manager.getSubscriptionEndsAt().isBefore(LocalDate.now())
                        ? LocalDate.now()
                        : manager.getSubscriptionEndsAt();
        manager.setSubscriptionEndsAt(base.plusMonths(1));
        manager.setActive(true);
        users.save(manager);
    }

    /** Blocks sign-in for the manager and their whole mess; data is kept. */
    public void deactivateManager(Long managerId) {
        UserEntity manager = requireManager(managerId);
        manager.setActive(false);
        users.save(manager);
    }

    public void reactivateManager(Long managerId) {
        UserEntity manager = requireManager(managerId);
        manager.setActive(true);
        users.save(manager);
    }

    /**
     * Permanently removes the manager and everything in their mess:
     * members, meal records and transactions. Other messes are untouched.
     */
    public void removeManager(Long managerId) {
        UserEntity manager = requireManager(managerId);
        Long messId = manager.getId();
        meals.deleteByMessOwnerId(messId);
        transactions.deleteByMessOwnerId(messId);
        users.deleteByMessOwnerId(messId);
    }

    private UserEntity requireManager(Long id) {
        UserEntity user = users.findById(id)
                .orElseThrow(() -> new NotFoundException("No manager with id " + id));
        if (user.getRole() != UserRole.MANAGER || !user.getId().equals(user.getMessOwnerId())) {
            throw new IllegalArgumentException("That account is not a mess-owning manager");
        }
        return user;
    }
}
