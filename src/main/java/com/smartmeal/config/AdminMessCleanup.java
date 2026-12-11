package com.smartmeal.config;

import com.smartmeal.entity.UserEntity;
import com.smartmeal.entity.UserRole;
import com.smartmeal.repository.MealRepository;
import com.smartmeal.repository.TransactionRepository;
import com.smartmeal.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.transaction.annotation.Transactional;

/**
 * One-time cleanup of the super admin's old single-mess data.
 *
 * <p>
 * The platform owner does not run a mess: managers run their own. Rows that
 * belong to the super admin's old mess ({@code messOwnerId} = admin id) —
 * its members, meal records and transactions — are removed on startup. The
 * admin account itself (username and password) is kept, and every approved
 * manager's mess is untouched because their rows carry a different
 * {@code messOwnerId}. Runs only in production ({@code meal.seed-data=false})
 * so demo/test data is never deleted; after the first run there is nothing
 * left to remove.
 * </p>
 */
@Configuration
public class AdminMessCleanup {

    @Value("${meal.seed-data:true}")
    private boolean seedData;

    @Bean
    @Order(200)
    @Transactional
    public ApplicationRunner removeAdminMessData(UserRepository users,
            MealRepository meals,
            TransactionRepository transactions) {
        return args -> {
            if (seedData) {
                return;
            }
            try {
                cleanup(users, meals, transactions);
            } catch (Exception ex) {
                // never let a cleanup failure take the whole app down
                System.out.println("[AdminMessCleanup] skipped: " + ex);
            }
        };
    }

    private void cleanup(UserRepository users, MealRepository meals,
            TransactionRepository transactions) {
            UserEntity admin = users.findFirstByRoleOrderByIdAsc(UserRole.ADMIN).orElse(null);
            if (admin == null) {
                return;
            }
            Long messId = admin.getId();
            meals.deleteByMessOwnerId(messId);
            transactions.deleteByMessOwnerId(messId);
            int removed = 0;
            for (UserEntity user : users.findByMessOwnerIdOrderByRoleAscFullNameAsc(messId)) {
                if (!user.getId().equals(admin.getId())) {
                    users.delete(user);
                    removed++;
                }
            }
            if (removed > 0) {
                System.out.println("[AdminMessCleanup] removed the super admin's old mess data ("
                        + removed + " account(s)); admin account kept");
            }
    }
}
