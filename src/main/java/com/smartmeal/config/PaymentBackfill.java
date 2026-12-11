package com.smartmeal.config;

import com.smartmeal.entity.SubscriptionPaymentEntity;
import com.smartmeal.entity.UserEntity;
import com.smartmeal.entity.UserRole;
import com.smartmeal.repository.SubscriptionPaymentRepository;
import com.smartmeal.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

import java.math.BigDecimal;

/**
 * Backfills the first-subscription payment for managers who were approved
 * before payment history existed. The subscription price is Tk 50 per
 * month, so a manager with no payment record at all (or a first record
 * with no amount) gets Tk 50 recorded for their first month. Managers
 * approved after payment history shipped already have an amount from the
 * Approve form and are untouched. Production only
 * ({@code meal.seed-data=false}); safe to run on every startup.
 */
@Configuration
public class PaymentBackfill {

    static final BigDecimal MONTHLY_PRICE = new BigDecimal("50");

    @Value("${meal.seed-data:true}")
    private boolean seedData;

    @Bean
    @Order(300)
    public ApplicationRunner backfillFirstPayments(UserRepository users,
            SubscriptionPaymentRepository payments) {
        return args -> {
            if (seedData) {
                return;
            }
            try {
                backfill(users, payments);
            } catch (Exception ex) {
                // never let a backfill failure take the whole app down
                System.out.println("[PaymentBackfill] skipped: " + ex);
            }
        };
    }

    private void backfill(UserRepository users, SubscriptionPaymentRepository payments) {
        for (UserEntity manager : users.findByRoleOrderByCreatedAtAsc(UserRole.MANAGER)) {
            if (!manager.getId().equals(manager.getMessOwnerId())) {
                continue; // co-manager inside someone else's mess, not a subscriber
            }
            var history = payments.findByManagerIdOrderByRecordedAtAsc(manager.getId());
            if (history.isEmpty()) {
                SubscriptionPaymentEntity payment = new SubscriptionPaymentEntity();
                payment.setManagerId(manager.getId());
                payment.setManagerName(manager.getFullName());
                payment.setUsername(manager.getUsername());
                payment.setKind("FIRST_SUBSCRIPTION");
                payment.setMonths(1);
                payment.setAmount(MONTHLY_PRICE);
                payment.setSubscriptionEndsAt(manager.getSubscriptionEndsAt());
                if (manager.getCreatedAt() != null) {
                    payment.setRecordedAt(manager.getCreatedAt());
                }
                payments.save(payment);
                System.out.println("[PaymentBackfill] recorded Tk 50 first subscription for "
                        + manager.getUsername());
            } else {
                history.stream()
                        .filter(p -> "FIRST_SUBSCRIPTION".equals(p.getKind())
                                && p.getAmount() == null)
                        .findFirst()
                        .ifPresent(p -> {
                            p.setAmount(MONTHLY_PRICE);
                            payments.save(p);
                            System.out.println("[PaymentBackfill] set Tk 50 first subscription for "
                                    + manager.getUsername());
                        });
            }
        }
    }
}
