package com.smartmeal.config;

import com.smartmeal.entity.MealEntity;
import com.smartmeal.entity.TransactionEntity;
import com.smartmeal.entity.UserEntity;
import com.smartmeal.entity.UserRole;
import com.smartmeal.repository.MealRepository;
import com.smartmeal.repository.TransactionRepository;
import com.smartmeal.repository.UserRepository;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.transaction.annotation.Transactional;

/**
 * One-time, idempotent migration to multi-manager messes.
 *
 * <p>
 * Rows created before mess sc existed have {@code messOwnerId = null}.
 * They all belong to the original single mess, so they are assigned to the
 * super admin (earliest ADMIN account): the admin owns that mess, and every
 * existing member, meal and transaction stays exactly where it was — only
 * now labelled with its mess. Rows that already carry a mess id are never
 * touched, so running this on every startup is safe.
 * </p>
 */
@Configuration
public class MessBackfill {

    @Bean
    @Order(100)
    @Transactional
    public ApplicationRunner backfillMessOwner(UserRepository users,
            MealRepository meals,
            TransactionRepository transactions) {
        return args -> {
            UserEntity superAdmin = users.findFirstByRoleOrderByIdAsc(UserRole.ADMIN).orElse(null);
            if (superAdmin == null) {
                return;
            }
            Long messId = superAdmin.getId();
            int fixed = 0;
            for (UserEntity user : users.findByMessOwnerIdIsNull()) {
                user.setMessOwnerId(user.getRole() == UserRole.ADMIN ? user.getId() : messId);
                users.save(user);
                fixed++;
            }
            for (MealEntity meal : meals.findByMessOwnerIdIsNull()) {
                meal.setMessOwnerId(messId);
                meals.save(meal);
                fixed++;
            }
            for (TransactionEntity tx : transactions.findByMessOwnerIdIsNull()) {
                tx.setMessOwnerId(messId);
                transactions.save(tx);
                fixed++;
            }
            for (UserEntity manager : users.findByRoleOrderByCreatedAtAsc(UserRole.MANAGER)) {
                if (manager.getId().equals(manager.getMessOwnerId())
                        && manager.getSubscriptionEndsAt() == null) {
                    java.time.LocalDate approved = manager.getCreatedAt() == null
                            ? java.time.LocalDate.now()
                            : manager.getCreatedAt().toLocalDate();
                    manager.setSubscriptionEndsAt(approved.plusMonths(1));
                    users.save(manager);
                    fixed++;
                }
            }
            if (fixed > 0) {
                System.out.println("[MessBackfill] assigned " + fixed
                        + " legacy row(s) to the super admin's mess");
            }
        };
    }
}
