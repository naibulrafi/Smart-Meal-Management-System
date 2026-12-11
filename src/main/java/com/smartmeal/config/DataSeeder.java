package com.smartmeal.config;

import com.smartmeal.entity.MealEntity;
import com.smartmeal.entity.TransactionEntity;
import com.smartmeal.entity.TransactionKind;
import com.smartmeal.entity.UserEntity;
import com.smartmeal.entity.UserRole;
import com.smartmeal.repository.MealRepository;
import com.smartmeal.repository.TransactionRepository;
import com.smartmeal.repository.UserRepository;
import com.smartmeal.util.PasswordHasher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Fills an empty database with realistic demo data on startup.
 *
 * <p>
 * This is what lets you open the web app and immediately see numbers.
 * Set {@code meal.seed-data=false} in the properties to start with an empty
 * database instead.
 * </p>
 */
@Configuration
public class DataSeeder {

    @Value("${meal.seed-data:true}")
    private boolean seedData;

    @Value("${meal.bootstrap-admin.username:}")
    private String bootstrapAdminUsername;

    @Value("${meal.bootstrap-admin.password:}")
    private String bootstrapAdminPassword;

    @Value("${meal.bootstrap-admin.full-name:Mess Administrator}")
    private String bootstrapAdminFullName;

    /**
     * Demo data is spread over the last two months so the reports look
     * realistic.  The {monthOffset} is read from application.properties
     * (meal.seed-month-offset) and defaults to 1 (= last month).
     */
    @Value("${meal.seed-month-offset:1}")
    private int seedMonthOffset;

    @Bean
    public ApplicationRunner seedDatabase(UserRepository users,
            MealRepository meals,
            TransactionRepository transactions) {
        return args -> {
            // repositories are only used INSIDE this lambda; Hibernate needs
            // the session to be open while we query and save
            if (users.count() > 0) {
                return; // existing database: never overwrite or reseed production data
            }

            if (!seedData) {
                if (bootstrapAdminUsername == null || bootstrapAdminUsername.isBlank()
                        || bootstrapAdminPassword == null || bootstrapAdminPassword.length() < 12 || bootstrapAdminPassword.length() > 72
                        || bootstrapAdminPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
                    throw new IllegalStateException(
                            "Empty production database: configure MEAL_BOOTSTRAP_ADMIN_USERNAME and "
                                    + "MEAL_BOOTSTRAP_ADMIN_PASSWORD (12 to 72 characters).");
                }
                System.out.println("[DataSeeder] creating the initial production administrator...");
                UserEntity admin = user(users, bootstrapAdminUsername, bootstrapAdminPassword,
                        bootstrapAdminFullName, "Meal Manager", UserRole.ADMIN);
                admin.setMessOwnerId(admin.getId());
                users.save(admin);
                return;
            }

            System.out.println("[DataSeeder] inserting demo data...");

            UserEntity admin = user(users, "admin", "admin123", "Mehedi Hasan", "CSE Hostel - Block B",
                    UserRole.ADMIN);
            admin.setMessOwnerId(admin.getId());
            users.save(admin);
            Long messId = admin.getId();
            UserEntity manager = user(users, "manager", "member123", "Tanvir Ahmed", null, UserRole.MANAGER);
            manager.setRoomNo("A-101");
            manager.setMessOwnerId(messId);
            users.save(manager);

            List<UserEntity> members = new ArrayList<>();
            members.add(member(users, "rafi", "Rafiul Islam", "A-102"));
            members.add(member(users, "nusrat", "Nusrat Jahan", "B-201"));
            members.add(member(users, "sakib", "Sakib Al Hasan", "B-202"));
            members.add(member(users, "mim", "Mim Akter", "C-301"));

            UserEntity staff = user(users, "cook", "member123", "Abdul Karim", null, UserRole.STAFF);
            staff.setJobTitle("Head Cook");
            staff.setMessOwnerId(messId);
            users.save(staff);
            for (UserEntity m : members) {
                m.setMessOwnerId(messId);
                users.save(m);
            }

            List<UserEntity> eaters = new ArrayList<>();
            eaters.add(manager);
            eaters.addAll(members);

            YearMonth month = YearMonth.now().minusMonths(seedMonthOffset);
            LocalDate start = month.atDay(1);
            int days = Math.min(month.lengthOfMonth(), 20);

            for (int day = 1; day <= days; day++) {
                for (int i = 0; i < eaters.size(); i++) {
                    UserEntity m = eaters.get(i);
                    int b = (i + day) % 4 == 0 ? 0 : 1;
                    int l = 1;
                    int d = (i * day) % 5 == 0 ? 0 : 1;
                    MealEntity meal = new MealEntity(m.getId(), start.plusDays(day - 1), b, l, d, "Regular");
                    meal.setMessOwnerId(messId);
                    meals.save(meal);
                }
            }

            for (int i = 0; i < eaters.size(); i++) {
                UserEntity m = eaters.get(i);
                TransactionEntity deposit = new TransactionEntity(TransactionKind.DEPOSIT,
                        start.plusDays(4), BigDecimal.valueOf(3000 + i * 500L));
                deposit.setMemberId(m.getId());
                deposit.setMessOwnerId(messId);
                deposit.setPaymentMethod(i % 2 == 0 ? "CASH" : "BKASH");
                deposit.setNote("Monthly deposit");
                transactions.save(deposit);
            }

            String[] markets = { "New Market", "Karwan Bazar", "Local Bazar" };
            long[] amounts = { 1500, 1200, 1800, 950, 1100 };
            for (int i = 0; i < amounts.length; i++) {
                TransactionEntity bazar = new TransactionEntity(TransactionKind.BAZAR,
                        start.plusDays(i * 3), BigDecimal.valueOf(amounts[i]));
                bazar.setMessOwnerId(messId);
                bazar.setCategory("Groceries");
                bazar.setCounterparty(markets[i % markets.length]);
                bazar.setNote("Weekly bazar");
                transactions.save(bazar);
            }

            TransactionEntity gas = new TransactionEntity(TransactionKind.OTHER_EXPENSE,
                    start.plusDays(2), BigDecimal.valueOf(350));
            gas.setMessOwnerId(messId);
            gas.setCategory("Gas bill");
            gas.setCounterparty("Titas Gas");
            transactions.save(gas);

            TransactionEntity cook = new TransactionEntity(TransactionKind.OTHER_EXPENSE,
                    start.plusDays(10), BigDecimal.valueOf(600));
            cook.setMessOwnerId(messId);
            cook.setCategory("Cook salary");
            cook.setCounterparty("Abdul Karim");
            transactions.save(cook);

            // a little data for the current month too
            LocalDate yesterday = LocalDate.now().minusDays(1);
            for (UserEntity m : eaters) {
                MealEntity meal = new MealEntity(m.getId(), yesterday, 1, 1, 1, "Regular");
                meal.setMessOwnerId(messId);
                meals.save(meal);
            }

            System.out.println("[DataSeeder] done. Login: admin/admin123 (ADMIN), rafi/member123 (MEMBER)");
        };
    }

    private UserEntity user(UserRepository users, String username, String password, String fullName,
            String messName, UserRole role) {
        UserEntity entity = new UserEntity();
        entity.setUsername(username);
        entity.setPasswordHash(PasswordHasher.hash(password));
        entity.setFullName(fullName);
        entity.setPhone("01711000000");
        entity.setRole(role);
        entity.setMessName(messName);
        entity.setActive(true);
        return users.save(entity);
    }

    private UserEntity member(UserRepository users, String username, String fullName, String roomNo) {
        UserEntity entity = new UserEntity();
        entity.setUsername(username);
        entity.setPasswordHash(PasswordHasher.hash("member123"));
        entity.setFullName(fullName);
        entity.setPhone("01711000000");
        entity.setRole(UserRole.MEMBER);
        entity.setRoomNo(roomNo);
        entity.setActive(true);
        return users.save(entity);
    }
}
